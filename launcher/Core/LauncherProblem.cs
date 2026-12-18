namespace ToolLauncher.Core;

// Expected failures have a stable translation key. Keep diagnostic detail separate.
internal sealed class LauncherProblem(string key, string details, Exception? cause = null)
    : InvalidOperationException(details, cause)
{
    public readonly string Key = key;
}
