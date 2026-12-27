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

public partial class MainWindow
{
    private async void VersionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (initializing || busy || gameRunning) return;
        TryAction("Select Minecraft version", () => { services.Settings.Save(services.Settings.Current with { SelectedVersion = (VersionList.SelectedItem as GameTarget)?.Minecraft }); services.Presence?.Refresh(); UpdateChrome(); search?.Cancel(); installedRead?.Cancel(); InstalledList.ItemsSource = CatalogList.ItemsSource = null; });
        if (page is "installed" or "home") await RefreshInstalledAsync();
        if (page == "mods") { offset = 0; await SearchAsync(); }
    }
    private void ClearVersionClick(object sender, RoutedEventArgs e) => VersionList.SelectedItem = null;
    private async void NavigationClick(object sender, RoutedEventArgs e) => await NavigateAsync((string)((Button)sender).Tag);
    private async Task NavigateAsync(string destination)
    {
        page = destination; search?.Cancel(); installedRead?.Cancel();
        RefreshAppearance();
        HomePage.Visibility = destination == "home" ? Visibility.Visible : Visibility.Collapsed;
        ModsPage.Visibility = destination == "mods" ? Visibility.Visible : Visibility.Collapsed;
        InstalledPage.Visibility = destination == "installed" ? Visibility.Visible : Visibility.Collapsed;
        SettingsPage.Visibility = destination == "settings" ? Visibility.Visible : Visibility.Collapsed;
        AccountsPage.Visibility = destination == "accounts" ? Visibility.Visible : Visibility.Collapsed;
        if (destination is "installed" or "home" && !busy) await RefreshInstalledAsync();
        if (destination == "mods") { offset = 0; await SearchAsync(); }
    }
    private async Task SearchAsync()
    {
        if (initializing || busy) return;
        search?.Cancel(); installedRead?.Cancel();
        using var cancellation = new CancellationTokenSource(); search = cancellation;
        CatalogEmpty.Visibility = CatalogList.Items.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        NextCatalogPage.IsEnabled = PreviousCatalogPage.IsEnabled = false;
        if (VersionList.SelectedItem is not GameTarget target) { search = null; CatalogList.ItemsSource = null; CatalogEmpty.Visibility = Visibility.Visible; CatalogEmpty.Text = LauncherLanguage.Get("selectFirst"); return; }
        CatalogEmpty.Text = LauncherLanguage.Get("search");
        try
        {
            string query = SearchInput.Text.Trim();
            int requestedOffset = offset;
            var result = await services.Catalog.SearchAsync(query, target, requestedOffset, cancellation.Token);
            var available = await profileWork.RunAsync(token => Task.FromResult(services.Mods.AvailableProjects(result.Projects, target, token)), cancellation.Token);
            if (windowClosed || cancellation.IsCancellationRequested || search != cancellation || !Equals(VersionList.SelectedItem, target)) return;
            CatalogList.ItemsSource = available; CatalogEmpty.Text = LauncherLanguage.Get("emptyMods");
            CatalogEmpty.Visibility = available.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
            NextCatalogPage.IsEnabled = result.HasNext; PreviousCatalogPage.IsEnabled = requestedOffset > 0;
            PageNumber.Text = (requestedOffset / 20 + 1).ToString();
        }
        catch (OperationCanceledException) when (cancellation.IsCancellationRequested) { }
        catch (Exception error) { services.Log.Error("Search unified mod catalog for " + target.Minecraft, error); if (windowClosed || search != cancellation || cancellation.IsCancellationRequested) return; CatalogList.ItemsSource = null; CatalogEmpty.Visibility = Visibility.Visible; CatalogEmpty.Text = LauncherLanguage.Get("catalogUnavailable"); Notice(new ErrorNotice("catalogUnavailable")); }
        finally { if (search == cancellation) search = null; }
    }
    private async void SearchClick(object sender, RoutedEventArgs e) { offset = 0; await SearchAsync(); }
    private async void SearchKey(object sender, KeyEventArgs e) { if (e.Key == Key.Enter) { offset = 0; await SearchAsync(); e.Handled = true; } }
    private async void PreviousClick(object sender, RoutedEventArgs e) { offset = Math.Max(0, offset - 20); await SearchAsync(); }
    private async void NextClick(object sender, RoutedEventArgs e) { offset = Math.Min(10000, offset + 20); await SearchAsync(); }
    private async void InstallClick(object sender, RoutedEventArgs e)
    {
        if (busy || gameRunning) return;
        var project = (ModProject)((Button)sender).DataContext;
        var target = Selected();
        await RunAsync("Install " + project.Title, async token =>
        {
            var progress = Progress();
            await profileWork.RunAsync(cancellation => services.Mods.InstallAsync(services.Sources.Single(source => source.Name == project.Source), project, target, progress, cancellation), token);
            Notice(project.Title + " · " + LauncherLanguage.Get("done"));
        });
    }
    private async Task RefreshInstalledAsync()
    {
        installedRead?.Cancel();
        using var cancellation = new CancellationTokenSource(); installedRead = cancellation;
        var target = VersionList.SelectedItem as GameTarget;
        summaryVersion = target?.Minecraft; summaryMods = null; summaryReadFailed = false; RefreshProfileSummary();
        InstalledEmpty.Text = LauncherLanguage.Get(target == null ? "selectFirst" : "readingMods");
        InstalledEmpty.Visibility = InstalledList.Items.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        try
        {
            var installed = target == null ? [] : await profileWork.RunAsync(token => Task.FromResult(services.Mods.Installed(target, token)), cancellation.Token);
            if (windowClosed || installedRead != cancellation || cancellation.IsCancellationRequested || !Equals(VersionList.SelectedItem, target)) return;
            InstalledList.ItemsSource = installed;
            summaryMods = installed; RefreshProfileSummary();
            InstalledEmpty.Text = LauncherLanguage.Get(target == null ? "selectFirst" : "emptyInstalled");
            InstalledEmpty.Visibility = installed.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        }
        catch (OperationCanceledException) when (cancellation.IsCancellationRequested) { }
        catch (Exception error)
        {
            services.Log.Error("Read profile mods", error);
            if (!windowClosed && installedRead == cancellation && !cancellation.IsCancellationRequested && Equals(VersionList.SelectedItem, target)) { summaryReadFailed = true; RefreshProfileSummary(); InstalledEmpty.Text = LauncherLanguage.Get("error"); Notice(ErrorNotice.From(error)); }
        }
        finally { if (installedRead == cancellation) installedRead = null; }
    }
    private async void ImportClick(object sender, RoutedEventArgs e)
    {
        if (busy || gameRunning) return;
        var dialog = new OpenFileDialog { Filter = "Fabric mod (*.jar)|*.jar", Multiselect = false };
        if (dialog.ShowDialog(this) != true) return;
        var target = Selected();
        await RunAsync("Import Fabric mod", async token =>
        {
            await profileWork.RunAsync(cancellation => { cancellation.ThrowIfCancellationRequested(); services.Mods.Import(dialog.FileName, target); return Task.CompletedTask; }, token);
            Notice(LauncherLanguage.Get("done"));
        });
    }
    private async void ToggleModClick(object sender, RoutedEventArgs e) => await ChangeModAsync((ModInfo)((Button)sender).DataContext, false);
    private async void RemoveModClick(object sender, RoutedEventArgs e) => await ChangeModAsync((ModInfo)((Button)sender).DataContext, true);
    private async Task ChangeModAsync(ModInfo mod, bool remove)
    {
        if (busy || gameRunning) return;
        var target = Selected();
        await RunAsync(remove ? "Remove profile mod" : "Toggle profile mod", token => profileWork.RunAsync(cancellation =>
        {
            cancellation.ThrowIfCancellationRequested();
            if (remove) services.Mods.Remove(mod, target); else services.Mods.Toggle(mod, target);
            return Task.CompletedTask;
        }, token));
    }
    private async void RefreshModsClick(object sender, RoutedEventArgs e) { if (!busy) await RefreshInstalledAsync(); }
}
