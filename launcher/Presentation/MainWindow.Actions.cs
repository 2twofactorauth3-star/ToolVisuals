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
    private async void SignInClick(object sender, RoutedEventArgs e)
    {
        await RunAsync("Microsoft account sign-in", async token =>
        {
            SavePreferences();
            await services.Accounts.SignInAsync(code => { Dispatcher.Invoke(() => { Notice(code.Code + "\n" + code.Message); OpenWebsite(code.VerificationUri); }); }, token);
            UpdateChrome(); Notice(services.Settings.Current.AccountName + " · Microsoft");
        });
    }
    private void SignOutClick(object sender, RoutedEventArgs e) => TryAction("Switch to local account", () => { services.AccountLibrary.UseLocal(NicknameInput.Text.Trim()); PopulateAccountSettings(); UpdateChrome(); });
    private void RefreshAccountChoices()
    {
        updatingAccounts = true;
        try
        {
            IReadOnlyList<SavedAccountChoice> choices = services.AccountLibrary.Profiles.Select(profile => new SavedAccountChoice(profile, profile.Name + " · " + (profile.Kind == AccountKind.Microsoft ? "Microsoft" : LauncherLanguage.Get("accountLocal")))).ToArray();
            if (AccountPicker.ItemsSource is IReadOnlyList<SavedAccountChoice> previous && previous.SequenceEqual(choices)) choices = previous;
            else AccountPicker.ItemsSource = HomeAccountPicker.ItemsSource = choices;
            var active = choices.FirstOrDefault(choice => choice.Profile.Identity == services.AccountLibrary.ActiveIdentity);
            AccountPicker.SelectedItem = HomeAccountPicker.SelectedItem = active;
            AccountSelectionHint.Text = active == null ? "" : active.Profile.RequiresSignIn ? LauncherLanguage.Get("accountSignInRequired") : active.Profile.Source;
        }
        finally { updatingAccounts = false; }
    }
    private void AccountSelected(object sender, SelectionChangedEventArgs e)
    {
        if (initializing || busy || updatingAccounts || ((ComboBox)sender).SelectedItem is not SavedAccountChoice selected) return;
        TryAction("Select saved launcher account", () => { services.AccountLibrary.Select(selected.Profile.Identity); PopulateAccountSettings(); UpdateChrome(); });
    }
    private void RemoveAccountClick(object sender, RoutedEventArgs e)
    {
        if (AccountPicker.SelectedItem is not SavedAccountChoice selected) return;
        TryAction("Remove saved launcher account", () => { services.AccountLibrary.Remove(selected.Profile.Identity); PopulateAccountSettings(); UpdateChrome(); });
    }
    private async void AccountImportClick(object sender, RoutedEventArgs e)
    {
        if (!busy) await AccountImportOverlay.OpenAsync(services);
    }
    private void SaveSettingsClick(object sender, RoutedEventArgs e) { if (!busy) TryAction("Save launcher settings", () => { SavePreferences(); Notice(LauncherLanguage.Get("saved")); }); }
    private void MemoryChanged(object sender, RoutedPropertyChangedEventArgs<double> e) { if (MemoryLabel != null) MemoryLabel.Text = (e.NewValue / 1024).ToString("0.##") + " " + LauncherLanguage.Get("gigabytes"); }
    private void JavaBrowseClick(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog { Filter = "Java (java.exe; javaw.exe)|java.exe;javaw.exe" };
        if (dialog.ShowDialog(this) == true) { if ((string)((Button)sender).Tag == "21") Java21Input.Text = dialog.FileName; else Java25Input.Text = dialog.FileName; }
    }
    private void LanguageSelected(object sender, SelectionChangedEventArgs e)
    {
        if (initializing || busy || LanguagePicker.SelectedValue is not string language
            || language == services.Settings.Current.Language) return;
        TryAction("Change launcher language", () =>
        {
            services.Settings.Save(services.Settings.Current with { Language = language });
            LauncherLanguage.Apply(language);
            if (noticeError != null) NoticeText.Text = services.Log.Redact(noticeError.Text);
            services.Presence?.Refresh();
        });
        UpdateChrome();
    }
    private void TryAction(string operationName, Action action)
    {
        try { action(); }
        catch (Exception error) { services.Log.Error(operationName, error); Notice(ErrorNotice.From(error)); }
    }
    private ErrorNotice? noticeError;
    private void Notice(ErrorNotice error) => Notice(error.Text, error);
    private void Notice(string text, ErrorNotice? error = null)
    {
        noticeError = error;
        NoticeText.Text = services.Log.Redact(text);
        NoticeBorder.Visibility = Visibility.Visible;
    }
    private void DismissNoticeClick(object sender, RoutedEventArgs e) => NoticeBorder.Visibility = Visibility.Collapsed;
    private void CancelClick(object sender, RoutedEventArgs e) => operation?.Cancel();
    private void OnClosing(object? sender, CancelEventArgs e)
    {
        if (busy) { e.Cancel = true; closeRequested = true; operation?.Cancel(); return; }
        if (PreferencesChanged() && MessageBox.Show(this, LauncherLanguage.Get("discardOnClose"), "ToolLauncher", MessageBoxButton.YesNo, MessageBoxImage.Question, MessageBoxResult.No) != MessageBoxResult.Yes) e.Cancel = true;
    }
    private void OpenWebsite(string url)
    {
        TryAction("Open project website", () => { var uri = new Uri(url); if (uri.Scheme != "https") throw new InvalidDataException("Only HTTPS websites may be opened"); Process.Start(new ProcessStartInfo(uri.AbsoluteUri) { UseShellExecute = true }); });
    }
    private void OpenFolder(string folder) => TryAction("Open launcher folder", () => { Directory.CreateDirectory(folder); Process.Start(new ProcessStartInfo("explorer.exe") { UseShellExecute = true, Arguments = '"' + folder + '"' }); });
    private void ModWebsiteClick(object sender, RoutedEventArgs e) => OpenWebsite(((ModProject)((Button)sender).DataContext).Website);
    private void CommunityClick(object sender, RoutedEventArgs e) => OpenWebsite("https://t.me/toolvisuals");
    private void SourceClick(object sender, RoutedEventArgs e) => OpenWebsite("https://github.com/2twofactorauth3-star/ToolVisuals");
    private void MojangPolicyClick(object sender, RoutedEventArgs e) => OpenWebsite("https://www.minecraft.net/en-us/usage-guidelines");
    private void SceneCreditClick(object sender, RoutedEventArgs e) => OpenWebsite("https://commons.wikimedia.org/wiki/File:Minecraft_-_Frozen_ocean.jpg");
    private void ProfileFolderClick(object sender, RoutedEventArgs e) => TryAction("Open Minecraft profile", () => OpenFolder(services.Paths.Profile(Selected().Minecraft)));
    private void LogsFolderClick(object sender, RoutedEventArgs e) => OpenFolder(services.Paths.Logs);
    private async void AccountSettingsClick(object sender, RoutedEventArgs e) => await NavigateAsync("accounts");
    private async void GameSettingsClick(object sender, RoutedEventArgs e) => await NavigateAsync("settings");
    private void HeaderDrag(object sender, MouseButtonEventArgs e) { if (e.ClickCount == 2) MaximizeClick(sender, e); else if (e.LeftButton == MouseButtonState.Pressed) DragMove(); }
    private void MinimizeClick(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;
    private void MaximizeClick(object sender, RoutedEventArgs e) => WindowState = WindowState == WindowState.Maximized ? WindowState.Normal : WindowState.Maximized;
    private void CloseClick(object sender, RoutedEventArgs e) => Close();
}
