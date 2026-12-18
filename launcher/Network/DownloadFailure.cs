using System.Net.Http;

namespace ToolLauncher.Network;

// Keep the technical cause in the log. Only the host and attempt count are UI data.
public sealed class DownloadFailure(string host, int attempts, Exception cause)
    : HttpRequestException($"GET {host} failed after {attempts} attempts", cause, (cause as HttpRequestException)?.StatusCode)
{
    public readonly string Host = host;
    public readonly int Attempts = attempts;
}

internal sealed class IncompleteDownload(string reason, Exception? cause = null) : HttpRequestException(reason, cause);
