using System.Text;
using ToolLauncher.Diagnostics;
using System.Net;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using ToolLauncher.Core;

namespace ToolLauncher.Network;

public sealed record RemoteFile(Uri Url, string? Hash = null, string Algorithm = "SHA256", long? Bytes = null);

public sealed class RemoteClient : IDisposable
{
    private static readonly string[] TrustedHosts = ["minecraft.net", "mojang.com", "fabricmc.net", "modrinth.com", "github.com", "githubusercontent.com", "adoptium.net", "maven.apache.org", "minecraftservices.com", "microsoftonline.com", "live.com", "xboxlive.com"];
    private readonly HttpClient client;
    private readonly SemaphoreSlim transfers = new(8);
    private readonly LauncherLog log;
    public RemoteClient(LauncherLog log, HttpMessageHandler? handler = null)
    {
        this.log = log;
        client = new(handler ?? new HttpClientHandler { AllowAutoRedirect = false, AutomaticDecompression = DecompressionMethods.All }) { Timeout = Timeout.InfiniteTimeSpan };
        client.DefaultRequestHeaders.UserAgent.ParseAdd($"ToolLauncher/{LauncherBuild.Version} (+https://github.com/2twofactorauth3-star/ToolVisuals)");
    }
    public static Uri Trusted(string url)
    {
        var uri = new Uri(url, UriKind.Absolute);
        if (uri.Scheme != "https" || !uri.IsDefaultPort || uri.UserInfo.Length > 0 || !TrustedHosts.Any(host => uri.Host == host || uri.Host.EndsWith("." + host, StringComparison.OrdinalIgnoreCase)))
            throw new InvalidDataException("Download source is not trusted: " + uri.Host);
        return uri;
    }
    private const int MaxAttempts = 3;

    // One budget per logical GET, including redirects, reading and verification.
    private async Task<T> RetryAsync<T>(Uri uri, TimeSpan limit, Func<CancellationToken, Task<T>> action, CancellationToken token)
    {
        for (int attempt = 1; ; attempt++)
        {
            token.ThrowIfCancellationRequested();
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(token);
            timeout.CancelAfter(limit);
            try { return await action(timeout.Token).ConfigureAwait(false); }
            catch (Exception error) when (error is HttpRequestException or OperationCanceledException or TimeoutException)
            {
                token.ThrowIfCancellationRequested();
                log.Info($"GET {uri.Host}, attempt {attempt}/{MaxAttempts} failed ({error.GetType().Name})");
                if (attempt == MaxAttempts) throw new DownloadFailure(uri.Host, attempt, error);
            }
            await Task.Delay(TimeSpan.FromSeconds(attempt), token).ConfigureAwait(false);
        }
    }

    public Task<JsonDocument> JsonAsync(string url, CancellationToken token)
    {
        var uri = Trusted(url);
        return RetryAsync(uri, TimeSpan.FromSeconds(45), async cancellation =>
        {
            using var memory = await ReadAsync(uri, 32 * 1024 * 1024, cancellation);
            try { return JsonDocument.Parse(memory.ToArray(), new JsonDocumentOptions { MaxDepth = 96 }); }
            catch (JsonException error) { throw new IncompleteDownload("Invalid JSON response", error); }
        }, token);
    }

    public Task<string> TextAsync(string url, CancellationToken token)
    {
        var uri = Trusted(url);
        return RetryAsync(uri, TimeSpan.FromSeconds(30), async cancellation =>
        {
            using var memory = await ReadAsync(uri, 1024 * 1024, cancellation);
            return Encoding.UTF8.GetString(memory.ToArray()).Trim();
        }, token);
    }

    private async Task<MemoryStream> ReadAsync(Uri uri, long limit, CancellationToken token)
    {
        using var response = await SendAsync(uri, token);
        var memory = new MemoryStream();
        try
        {
            await CopyBoundedAsync(response.Content, memory, limit, token);
            return memory;
        }
        catch { memory.Dispose(); throw; }
    }

    public async Task DownloadAsync(RemoteFile file, string destination, CancellationToken token)
    {
        var uri = Trusted(file.Url.AbsoluteUri);
        token.ThrowIfCancellationRequested();
        if (File.Exists(destination) && await MatchesAsync(destination, file, token)) return;
        await RetryAsync(uri, TimeSpan.FromMinutes(12), async cancellation =>
        {
            await transfers.WaitAsync(cancellation);
            try
            {
                await DownloadOnceAsync(file, destination, cancellation);
                return true;
            }
            finally { transfers.Release(); }
        }, token);
    }

    private async Task DownloadOnceAsync(RemoteFile file, string destination, CancellationToken token)
    {
        string temporary = destination + "." + Guid.NewGuid().ToString("N") + ".download";
        try
        {
            using var response = await SendAsync(file.Url, token);
            long limit = file.Bytes ?? 1024L * 1024 * 1024;
            if (limit is <= 0 or > 1024L * 1024 * 1024 || response.Content.Headers.ContentLength > limit)
                throw new InvalidDataException("Download exceeds its declared size");
            Directory.CreateDirectory(Path.GetDirectoryName(destination)!);
            await using (var output = new FileStream(temporary, FileMode.CreateNew, FileAccess.Write, FileShare.None, 131072, FileOptions.Asynchronous))
                await CopyBoundedAsync(response.Content, output, limit, token);
            if (file.Hash != null && !await MatchesAsync(temporary, file, token) ||
                file.Hash == null && (new FileInfo(temporary).Length == 0 || file.Bytes.HasValue && new FileInfo(temporary).Length != file.Bytes.Value))
                throw new IncompleteDownload("Download checksum or size mismatch: " + Path.GetFileName(destination));
            token.ThrowIfCancellationRequested();
            File.Move(temporary, destination, true);
        }
        finally { if (File.Exists(temporary)) File.Delete(temporary); }
    }
    public static async Task<bool> MatchesAsync(string path, RemoteFile file, CancellationToken token)
    {
        if (file.Bytes.HasValue && new FileInfo(path).Length != file.Bytes.Value) return false;
        if (file.Hash == null) return false;
        await using var stream = File.OpenRead(path);
        using var hash = IncrementalHash.CreateHash(new HashAlgorithmName(file.Algorithm));
        byte[] buffer = new byte[131072];
        int count;
        while ((count = await stream.ReadAsync(buffer, token)) != 0) hash.AppendData(buffer.AsSpan(0, count));
        return Convert.ToHexString(hash.GetHashAndReset()).Equals(file.Hash, StringComparison.OrdinalIgnoreCase);
    }
    private async Task<HttpResponseMessage> SendAsync(Uri uri, CancellationToken token)
    {
        for (int redirect = 0; redirect <= 8; redirect++)
        {
            using var request = new HttpRequestMessage(HttpMethod.Get, Trusted(uri.AbsoluteUri));
            HttpResponseMessage response;
            try { response = await client.SendAsync(request, HttpCompletionOption.ResponseHeadersRead, token); }
            catch (IOException error) { throw new HttpRequestException("Connection interrupted", error); }
            if ((int)response.StatusCode is >= 300 and < 400 && response.Headers.Location is { } location)
            {
                response.Dispose();
                uri = location.IsAbsoluteUri ? location : new Uri(uri, location);
                continue;
            }
            if (!response.IsSuccessStatusCode)
            {
                var error = new HttpRequestException("HTTP " + (int)response.StatusCode + " from " + uri.Host, null, response.StatusCode);
                response.Dispose(); throw error;
            }
            return response;
        }
        throw new InvalidDataException("Too many download redirects");
    }
    private static async Task CopyBoundedAsync(HttpContent content, Stream destination, long maximum, CancellationToken token)
    {
        Stream source;
        try { source = await content.ReadAsStreamAsync(token); }
        catch (IOException error) { throw new HttpRequestException("Could not open response", error); }
        await using var input = source;
        byte[] buffer = new byte[131072];
        long total = 0;
        while (true)
        {
            int count;
            try { count = await input.ReadAsync(buffer, token); }
            catch (IOException error) { throw new HttpRequestException("Connection lost while reading", error); }
            if (count == 0) break;
            total += count;
            if (total > maximum) throw new InvalidDataException("Response exceeds its size limit");
            await destination.WriteAsync(buffer.AsMemory(0, count), token);
        }
        if (total == 0 || content.Headers.ContentLength is long expected && total != expected)
            throw new IncompleteDownload("Truncated HTTP response");
    }
    public void Dispose() { client.Dispose(); transfers.Dispose(); }
}
