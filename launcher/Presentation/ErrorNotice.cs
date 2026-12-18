using System.IO;
using System.Net.Http;
using System.Security.Authentication;
using System.Text.Json;
using ToolLauncher.Core;
using ToolLauncher.Minecraft;
using ToolLauncher.Minecraft.GarbageCollection;
using ToolLauncher.Mods.Installation;
using ToolLauncher.Network;

namespace ToolLauncher.Presentation;

// Store only safe display data so an open notice can follow a language change.
internal sealed record ErrorNotice(string Key, string? SourceName = null, int Attempts = 0, int? Status = null)
{
    public string Text
    {
        get
        {
            string reason = LauncherLanguage.Get(Key);
            if (Status is int code) reason = string.Format(reason, code);
            if (Attempts > 0) return string.Format(LauncherLanguage.Get("downloadFailed"), SourceName, Attempts, reason);
            return SourceName == null ? reason : SourceName + " · " + reason;
        }
    }

    public static ErrorNotice From(Exception error)
    {
        if (error is AggregateException aggregate) error = aggregate.GetBaseException();
        if (error is DownloadFailure failure)
            return NetworkReason(failure.InnerException!) with { SourceName = failure.Host, Attempts = failure.Attempts };
        return error switch
        {
            LauncherProblem problem => new(problem.Key),
            ProfileBusyException => new("profileBusy"),
            ManualDownloadRequired => new("manualDownload"),
            GarbageCollectorException gc => new("gcUnavailable", GarbageCollectorInfo.Find(gc.Collector).Name),
            HttpRequestException or AuthenticationException or OperationCanceledException or TimeoutException => NetworkReason(error),
            UnauthorizedAccessException => new("accessDenied"),
            IOException io when (io.HResult & 0xffff) is 39 or 112 => new("diskFull"),
            IOException => new("fileFailed"),
            InvalidDataException or JsonException or FormatException => new("invalidData"),
            _ => new("unexpectedError")
        };
    }

    private static ErrorNotice NetworkReason(Exception error) => error switch
    {
        OperationCanceledException or TimeoutException => new("networkTimeout"),
        IncompleteDownload => new("invalidDownload"),
        HttpRequestException { StatusCode: { } code } => new("httpError", Status: (int)code),
        HttpRequestException { HttpRequestError: HttpRequestError.NameResolutionError } => new("dnsError"),
        HttpRequestException { HttpRequestError: HttpRequestError.SecureConnectionError }
            or AuthenticationException or { InnerException: AuthenticationException } => new("tlsError"),
        _ => new("networkError")
    };
}
