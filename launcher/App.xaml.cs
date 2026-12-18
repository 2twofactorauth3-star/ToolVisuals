using System.Security.Cryptography;
using System.Text;
using ToolLauncher.Storage;
using System.Diagnostics;
using System.Windows;
using System.Windows.Threading;
using ToolLauncher.Core;
using ToolLauncher.Presentation;
using ToolLauncher.Minecraft;

namespace ToolLauncher;

public partial class App : Application
{
    private Mutex? singleInstance;
    private LauncherServices? services;
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        LauncherPaths? paths = null;
        try
        {
            string? dataRoot = null;
            for (int index = 0; index < e.Args.Length; index++)
                if (e.Args[index] == "--data-root" && index + 1 < e.Args.Length) dataRoot = Path.GetFullPath(e.Args[++index]);
            paths = new LauncherPaths(dataRoot);
            MemoryBudget memory = MemoryBudget.Detect();
            memory.EnsureSupported();
            string identity = Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(paths.Root.ToLowerInvariant())))[..20];
            singleInstance = new Mutex(true, "Local\\ToolLauncher-" + identity, out bool created);
            if (!created) { ApplyStartupLanguage(paths); MessageBox.Show(LauncherLanguage.Get("alreadyRunning"), "ToolLauncher"); Shutdown(); return; }
            services = new(paths.Root, memory: memory);
            services.Log.Info($"ToolLauncher {LauncherBuild.Version} started");
            Native.NativeJarScanner.VerifyAbi();
            services.Log.Info("Native Rust archive scanner ABI 1 initialized");
            DispatcherUnhandledException += UiError;
            TaskScheduler.UnobservedTaskException += (_, args) => { services.Log.Error("Background task", args.Exception); args.SetObserved(); };
            AppDomain.CurrentDomain.UnhandledException += (_, args) => services.Log.Error("Unhandled launcher exception", args.ExceptionObject as Exception ?? new Exception(args.ExceptionObject.ToString()));
            LauncherLanguage.Apply(services.Settings.Current.Language);
            MainWindow = new MainWindow(services);
            services.Log.Info("ToolLauncher window prepared");
            MainWindow.Show();
            services.Log.Info("ToolLauncher window initialized");
        }
        catch (Exception error)
        {
            if (paths != null) ApplyStartupLanguage(paths);
            services?.Log.Error("Start ToolLauncher", error);
            MessageBox.Show(ErrorNotice.From(error).Text, "ToolLauncher", MessageBoxButton.OK, MessageBoxImage.Error); Shutdown(1);
        }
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
        if (services != null)
        {
            try { services.DisposeAsync().AsTask().GetAwaiter().GetResult(); services.Log.Info("ToolLauncher stopped"); }
            catch (Exception error) { services.Log.Error("Close launcher services", error); }
        }
        singleInstance?.Dispose(); base.OnExit(e);
    }
}
