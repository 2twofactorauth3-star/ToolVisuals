using ToolLauncher.Storage;
using System.Windows;
using System.Windows.Threading;
using ToolLauncher.Core;
using ToolLauncher.Presentation;

namespace ToolLauncher;

public partial class App : Application
{
    internal LauncherEntry Entry { get; init; } = null!;
    private LauncherServices? services;

    protected override async void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        try
        {
            await Entry.Prepared;
            services = Entry.Services;
            if (Entry.Canceled)
            {
                Shutdown();
                return;
            }
            if (services == null)
            {
                Entry.Splash.Close();
                ApplyStartupLanguage(Entry.Paths!);
                MessageBox.Show(LauncherLanguage.Get("alreadyRunning"), "ToolLauncher");
                Shutdown();
                return;
            }
            Entry.Splash.Update(services.Settings.Current.Language == "ru", true, 2);
            DispatcherUnhandledException += UiError;
            TaskScheduler.UnobservedTaskException += (_, args) => { services.Log.Error("Background task", args.Exception); args.SetObserved(); };
            AppDomain.CurrentDomain.UnhandledException += (_, args) => services.Log.Error("Unhandled launcher exception", args.ExceptionObject as Exception ?? new Exception(args.ExceptionObject.ToString()));
            var verifyScanner = Task.Run(Native.NativeJarScanner.VerifyAbi);
            try
            {
                LauncherLanguage.Apply(services.Settings.Current.Language);
                MainWindow = new MainWindow(services);
            }
            finally
            {
                await verifyScanner;
                services.Log.Info("Native Rust archive scanner ABI 1 initialized");
            }
            services.Log.Info("ToolLauncher window prepared");
            if (Entry.Canceled)
            {
                Shutdown();
                return;
            }
            MainWindow.ContentRendered += FirstPaint;
            MainWindow.Show();
            services.Log.Info("ToolLauncher window initialized");
        }
        catch (Exception error)
        {
            Entry.Splash.Close();
            services ??= Entry.Services;
            if (Entry.Paths != null) ApplyStartupLanguage(Entry.Paths);
            services?.Log.Error("Start ToolLauncher", error);
            MessageBox.Show(ErrorNotice.From(error).Text, "ToolLauncher", MessageBoxButton.OK, MessageBoxImage.Error); Shutdown(1);
        }
    }
    private void FirstPaint(object? sender, EventArgs e)
    {
        MainWindow.ContentRendered -= FirstPaint;
        Entry.Splash.Close();
        services?.Log.Info($"ToolLauncher first frame after {Entry.Clock.ElapsedMilliseconds} ms from managed entry");
        if (Entry.Canceled) MainWindow.Close();
    }

    private static void ApplyStartupLanguage(LauncherPaths paths)
    {
        // An early failure may occur before the settings service exists.
        try { LauncherLanguage.Apply(AtomicJson.Read<LauncherSettings>(paths.Settings).Language); }
        catch (Exception error) when (error is IOException or InvalidDataException
            or UnauthorizedAccessException or System.Text.Json.JsonException) { LauncherLanguage.Apply("en"); }
    }
    private void UiError(object sender, DispatcherUnhandledExceptionEventArgs e)
    {
        services?.Log.Error("Launcher interface", e.Exception);
        MessageBox.Show(ErrorNotice.From(e.Exception).Text, "ToolLauncher", MessageBoxButton.OK, MessageBoxImage.Error); e.Handled = true;
    }
    protected override void OnExit(ExitEventArgs e)
    {
        Entry.Splash.Close();
        if (services != null)
        {
            try { services.DisposeAsync().AsTask().GetAwaiter().GetResult(); services.Log.Info("ToolLauncher stopped"); }
            catch (Exception error) { services.Log.Error("Close launcher services", error); }
        }
        base.OnExit(e);
    }
}
