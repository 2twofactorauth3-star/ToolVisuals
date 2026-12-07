using System.Diagnostics;
using System.Net.Http;
using System.Net.Http.Json;
using System.Security.Cryptography;
using System.Text.Json;

namespace ToolLauncher.Minecraft;

internal static class LaunchActivity
{
    private const string RunVariable = "TOOLVISUALS_ACTIVITY_RUN";
    private const string TicketVariable = "TOOLVISUALS_ACTIVITY_TICKET";
    private static readonly Uri Endpoint = new("https://toolrise.space/api/visuals-sync/v1/activity/anonymous/launch");
    private static readonly HttpClient Client = new(new HttpClientHandler { AllowAutoRedirect = false })
    {
        Timeout = TimeSpan.FromSeconds(2),
        MaxResponseContentBufferSize = 4096
    };

    internal static async Task PrepareAsync(ProcessStartInfo game, CancellationToken cancellation)
    {
        game.Environment.Remove(RunVariable);
        game.Environment.Remove(TicketVariable);
        var runId = Convert.ToHexStringLower(RandomNumberGenerator.GetBytes(32));
        try
        {
            using var response = await Client.PostAsJsonAsync(Endpoint, new { runId }, cancellation).ConfigureAwait(false);
            if (!response.IsSuccessStatusCode) return;
            var claim = await response.Content.ReadFromJsonAsync<LaunchClaim>(cancellationToken: cancellation).ConfigureAwait(false);
            if (claim?.Ticket is not { Length: 64 } ticket || !ticket.All(character => char.IsAsciiHexDigitLower(character))) return;
            game.Environment[RunVariable] = runId;
            game.Environment[TicketVariable] = ticket;
        }
        catch (Exception error) when (!cancellation.IsCancellationRequested && error is HttpRequestException or JsonException or OperationCanceledException)
        {
            // Launch still works when the activity service is unavailable.
        }
    }

    private sealed record LaunchClaim(string Ticket);
}
