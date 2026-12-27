using ToolLauncher.Mods.Catalog;
using ToolLauncher.Core.Operations;
using ToolLauncher.Presentation.Operations;
using ToolLauncher.Mods.Installation;
using System.ComponentModel;
using System.Diagnostics;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using Microsoft.Win32;
using ToolLauncher.Accounts;
using ToolLauncher.Core;
using ToolLauncher.Minecraft;
using ToolLauncher.Storage;
using ToolLauncher.Presentation.Accounts;
using ToolLauncher.Accounts.Profiles;
using ToolLauncher.Minecraft.GarbageCollection;

namespace ToolLauncher.Presentation;

public partial class MainWindow : Window
{
    private readonly LauncherServices services;
    private bool initializing = true;
    private bool busy;
    private bool gameRunning;
    private bool closeRequested;
    private bool updatingAccounts;
    private string page = "home";
    private int offset;
    private CancellationTokenSource? operation;
    private CancellationTokenSource? search;
    private Task? gameCompletion;
    private readonly BackgroundWork profileWork = new();
    private CancellationTokenSource? installedRead;
    private IReadOnlyList<ModInfo>? summaryMods;
    private string? summaryVersion;
    private bool summaryReadFailed;
    private LatestProgress<InstallProgress>? operationProgress;
    private bool windowClosed;
    private bool populatingSettings;
    public MainWindow(LauncherServices services)
    {
        this.services = services;
        InitializeComponent();
        ConnectImageEvents();
        ConnectActivityEvents();
        MemorySlider.Minimum = MemoryBudget.MinimumMiB;
        MemorySlider.Maximum = services.Settings.Memory.MaximumMiB;
        VersionList.ItemsSource = GameTarget.All;
        VersionList.SelectedItem = GameTarget.All.SingleOrDefault(target => target.Minecraft == services.Settings.Current.SelectedVersion);
        SearchInput.TextChanged += (_, _) => SearchPlaceholder.Visibility = SearchInput.Text.Length == 0 ? Visibility.Visible : Visibility.Collapsed;
        ConnectGarbageCollectionEvents(); PopulateSettings(); ConnectPreferenceEvents(); initializing = false; UpdateChrome();
        AccountImportOverlay.SettingsChanged += (_, _) => { PopulateAccountSettings(); UpdateChrome(); };
        ContentRendered += InitializeProfile;
        Closing += OnClosing;
        Closed += (_, _) => { windowClosed = true; UpdateWindowActivity(); search?.Cancel(); installedRead?.Cancel(); AccountImportOverlay.Cancel(); };
    }
    private async void InitializeProfile(object? sender, EventArgs e)
    {
        ContentRendered -= InitializeProfile;
        await System.Windows.Threading.Dispatcher.Yield(System.Windows.Threading.DispatcherPriority.Loaded);
        if (windowClosed) return;
        if (services.Settings.LoadError != null)
        {
            Notice(new ErrorNotice("settingsFailed"));
            if (page == "home" && !busy) await RefreshInstalledAsync();
            return;
        }
        if (!services.Settings.Current.AccountImportCompleted) await AccountImportOverlay.OpenAsync(services);
        if (!windowClosed) await RunAsync("Check Java security", token => CheckJavaSecurityAsync(null, token));
    }

    private GameTarget Selected() => VersionList.SelectedItem as GameTarget ?? throw new LauncherProblem("selectFirst", "No version selected");
    private void UpdateChrome()
    {
        var settings = services.Settings.Current;
        RefreshAppearance();
        RefreshCollectorSelection();
        LanguagePicker.SelectedValue = settings.Language;
        RefreshAccountChoices();
        MemoryBudgetHint.Text = string.Format(LauncherLanguage.Get("memoryBudget"), (services.Settings.Memory.TotalMiB / 1024d).ToString("0.#"), (services.Settings.Memory.MaximumMiB / 1024d).ToString("0.#"));
        bool signInRequired = settings.UseMicrosoft && string.IsNullOrEmpty(settings.RefreshToken);
        PlayButton.IsEnabled = !busy && !gameRunning && !signInRequired && settings.SelectedVersion != null;
        LaunchStatus.Visibility = busy || signInRequired || gameRunning || settings.SelectedVersion == null ? Visibility.Visible : Visibility.Collapsed;
        PlayActionText.Text = LauncherLanguage.Get(gameRunning ? "runningAction" : busy ? "busyAction" : "play");
        LaunchStateText.Text = LauncherLanguage.Get(gameRunning ? "running" : busy ? "launchBusy" : signInRequired ? "launchSignIn" : settings.SelectedVersion == null ? "launchChoose" : "launchReady");
        LaunchStateDot.Background = new SolidColorBrush(gameRunning || PlayButton.IsEnabled ? Color.FromRgb(75, 203, 117) : Color.FromRgb(221, 175, 92));
        if (!busy) StatusText.Text = signInRequired ? LauncherLanguage.Get("accountSignInRequired")
            : gameRunning ? LauncherLanguage.Get("running") : settings.SelectedVersion == null ? LauncherLanguage.Get("selectFirst") : "";
        VersionList.IsEnabled = !busy && !gameRunning;
        HomeAccountPicker.IsEnabled = AccountPicker.IsEnabled = !busy;
        SettingsFields.IsEnabled = AccountFields.IsEnabled = !busy;
        bool canModify = !busy && !gameRunning && settings.SelectedVersion != null;
        ModActions.IsEnabled = CatalogActions.IsEnabled = canModify;
        Resources["CanModifyMods"] = canModify;
        Resources["CanOpenProfile"] = settings.SelectedVersion != null;
        UpdatePreferencesState();
        LanguagePicker.IsEnabled = !busy;
        CancelButton.Visibility = busy ? Visibility.Visible : Visibility.Collapsed;
        InstallBar.Visibility = busy ? Visibility.Visible : Visibility.Collapsed;
    }
    private async Task RunAsync(string name, Func<CancellationToken, Task> action)
    {
        if (busy) return;
        search?.Cancel(); installedRead?.Cancel();
        using var cancellation = new CancellationTokenSource(); operation = cancellation; busy = true;
        NoticeBorder.Visibility = Visibility.Collapsed;
        using var progress = new LatestProgress<InstallProgress>(Dispatcher, ApplyProgress);
        operationProgress = progress;
        progressIndeterminate = true; StatusText.Text = LauncherLanguage.Get("busy"); UpdateChrome();
        try { await action(cancellation.Token); }
        catch (OperationCanceledException) when (cancellation.IsCancellationRequested) { StatusText.Text = LauncherLanguage.Get("cancel"); }
        catch (ManualDownloadRequired manual) { Notice(ErrorNotice.From(manual)); OpenWebsite(manual.Website); }
        catch (Exception error) { services.Log.Error(name, error); Notice(ErrorNotice.From(error)); }
        finally
        {
            progress.Dispose(); operationProgress = null; operation = null; busy = false; progressIndeterminate = false; UpdateChrome();
            if (closeRequested) { closeRequested = false; Close(); }
            else if (page is "installed" or "home") await RefreshInstalledAsync();
            else if (page == "mods") await SearchAsync();
        }
    }
    private IProgress<InstallProgress> Progress() => operationProgress ?? throw new InvalidOperationException("No launcher operation is active");
    private void ApplyProgress(InstallProgress value)
    {
        string stage = value.Stage switch { "java" => "javaDownload", "mods" => "modDownload", _ => value.Stage };
        StatusText.Text = LauncherLanguage.Get(stage) + (value.Total > 0 ? "  ·  " + value.Done + " / " + value.Total : "…");
        progressIndeterminate = value.Total == 0; InstallBar.Value = value.Fraction * 100; RefreshMotion();
    }
    private async void PlayClick(object sender, RoutedEventArgs e)
    {
        if (gameRunning || busy) return;
        await RunAsync("Prepare and launch Minecraft", async token =>
        {
            if (PreferencesChanged()) SavePreferences();
            GameTarget target = Selected();
            await CheckJavaSecurityAsync(target, token);
            ProfileLease? lease = ProfileLease.Acquire(services.Paths.Profile(target.Minecraft));
            try
            {
                StatusText.Text = LauncherLanguage.Get("auth");
                GameAccount account = await services.Accounts.CurrentAsync(token);
                var settings = services.Settings.Current;
                var progress = Progress();
                InstalledGame installed = await profileWork.RunAsync(cancellation => services.Installer.PrepareAsync(target, settings, progress, cancellation), token);
                await CheckJavaSecurityAsync(target, token);
                settings = services.Settings.Current;
                string? checkedJava = await profileWork.RunAsync(cancellation => new JavaRuntime(services.Paths, services.Remote, services.Log).FindInstalledAsync(target, settings, cancellation), token);
                installed = installed with { Java = checkedJava ?? throw new InvalidDataException("Java disappeared before launch") };
                token.ThrowIfCancellationRequested();
                services.Presence?.Suspend(true);
                GameSession session;
                if (settings.GarbageCollection.For(target) != GarbageCollector.Auto) StatusText.Text = LauncherLanguage.Get("gcChecking");
                try { session = await profileWork.RunAsync(cancellation => services.Runner.StartAsync(installed, account, settings, lease, cancellation), token); }
                catch { services.Presence?.Suspend(false); throw; }
                lease = null; gameRunning = true;
                gameCompletion = ObserveGameAsync(session);
                if (settings.MinimizeOnLaunch) WindowState = WindowState.Minimized;
            }
            finally { lease?.Dispose(); }
        });
    }
    private async Task ObserveGameAsync(GameSession session)
    {
        try { if (await session.CompletionAsync() != 0) Notice(new ErrorNotice("exitError")); }
        catch (Exception error) { services.Log.Error("Monitor Minecraft process", error); Notice(ErrorNotice.From(error)); }
        finally { gameRunning = false; services.Presence?.Suspend(false); UpdateChrome(); }
    }
}
