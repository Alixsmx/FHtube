package com.newtube.mobile.ui.settings;

import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import com.liskovsoft.appupdatechecker2.AppUpdateChecker;
import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AppUpdatePresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.about.AboutShareRows;
import com.newtube.mobile.ui.common.ThemeMode;

import com.newtube.mobile.ui.common.BatterySaver;

import java.util.ArrayList;
import java.util.List;

/**
 * The phone Settings tree (issue #2), modelled on YouTube's: a top level of sections with icons,
 * each opening one short page. Pages are built on demand from the prefs classes; page ids are plain
 * strings so a recreated screen rebuilds the same pages.
 *
 * <pre>
 * Settings
 *   [ Search settings ]          (SettingsSearchFragment: every row of every page)
 *   App:    General · Customization · Feeds · History and privacy · Downloads · Notifications
 *   Video:  Playback · Video quality · Audio quality · Captions · SponsorBlock · DeArrow
 *   Other:  Party · Backup and restore · Advanced · About
 * </pre>
 */
public final class SettingsPages {
    public static final String ROOT = "root";
    public static final String GENERAL = "general";
    public static final String CUSTOMIZE = "customize";
    public static final String CUSTOMIZE_THEME = "customize_theme";
    public static final String CUSTOMIZE_LISTS = "customize_lists";
    public static final String CUSTOMIZE_PLAYER = "customize_player";
    public static final String CUSTOMIZE_BARS = "customize_bars";
    public static final String CUSTOMIZE_NAV = "customize_nav";
    public static final String CUSTOMIZE_EFFECTS = "customize_effects";
    public static final String HAPTICS = "haptics"; // MEETUBE(issue #409)
    public static final String FEEDS = "feeds";
    public static final String FEEDS_TABS = "feeds_tabs";
    public static final String FEEDS_HIDDEN = "feeds_hidden";
    public static final String FEEDS_MENU = "feeds_menu";
    public static final String PLAYER_BUTTONS = "player_buttons";
    public static final String PLAYER_MENU = "player_menu"; // MEETUBE(issue #597)
    public static final String PRIVACY = "privacy";
    public static final String PLAYBACK = "playback";
    public static final String FULLSCREEN_INFO = "fullscreen_info"; // MEETUBE(issue #599)
    public static final String PREVIEWS = "previews";
    public static final String QUALITY = "quality";
    public static final String AUDIO = "audio";
    public static final String CAPTIONS = "captions";
    public static final String SPONSORBLOCK = "sponsorblock";
    public static final String DEARROW = "dearrow";
    public static final String DOWNLOADS = "downloads";
    public static final String SMART_OFFLINE = "smart_offline"; // MEETUBE(issue #301)
    public static final String NOTIFICATIONS = "notifications";
    public static final String DISCORD = "discord"; // MEETUBE(discord)
    public static final String DEVICES = "devices"; // FHTUBE
    public static final String BACKUP = "backup";
    public static final String STORAGE = "storage";
    public static final String BATTERY = "battery";
    public static final String ADVANCED = "advanced";
    public static final String ABOUT = "about";
    public static final String ABOUT_CONTRIBUTORS = "about_contributors";

    /** A built page: its title and rows. */
    public static final class Page {
        final CharSequence title;
        final List<SettingsRow> rows;

        Page(CharSequence title, List<SettingsRow> rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    private SettingsPages() {
    }

    @NonNull
    static Page build(@NonNull Context context, @NonNull String id) {
        switch (id) {
            case GENERAL:
                return AppPages.general(context);
            case CUSTOMIZE:
                return AppPages.customize(context);
            case CUSTOMIZE_THEME:
                return AppPages.customizeTheme(context);
            case CUSTOMIZE_LISTS:
                return AppPages.customizeLists(context);
            case CUSTOMIZE_PLAYER:
                return AppPages.customizePlayer(context);
            case CUSTOMIZE_BARS:
                return AppPages.customizeBars(context);
            case CUSTOMIZE_NAV:
                return AppPages.customizeNav(context);
            case CUSTOMIZE_EFFECTS:
                return AppPages.customizeEffects(context);
            case HAPTICS:
                return AppPages.haptics(context);
            case FEEDS:
                return AppPages.feeds(context);
            case FEEDS_TABS:
                return AppPages.tabs(context);
            case FEEDS_HIDDEN:
                return AppPages.hidden(context);
            case FEEDS_MENU:
                return AppPages.videoMenu(context);
            case PLAYER_BUTTONS:
                return AppPages.playerButtons(context);
            case PLAYER_MENU:
                return AppPages.playerMenu(context);
            case PRIVACY:
                return AppPages.privacy(context);
            case PLAYBACK:
                return PlayerPages.playback(context);
            case FULLSCREEN_INFO:
                return PlayerPages.fullscreenInfo(context);
            case PREVIEWS:
                return PlayerPages.previews(context);
            case QUALITY:
                return PlayerPages.quality(context);
            case AUDIO:
                return PlayerPages.audio(context);
            case CAPTIONS:
                return PlayerPages.captions(context);
            case SPONSORBLOCK:
                return PlayerPages.sponsorBlock(context);
            case DEARROW:
                return PlayerPages.deArrow(context);
            case DOWNLOADS:
                return DownloadPages.downloads(context);
            case SMART_OFFLINE:
                return DownloadPages.smartOffline(context);
            case NOTIFICATIONS:
                return NotificationPages.notifications(context);
            case DISCORD:
                return DiscordPages.discord(context);
            case DEVICES:
                return devices(context);
            case BACKUP:
                return AppPages.backup(context);
            case STORAGE:
                return StoragePage.page(context);
            case BATTERY:
                return BatteryPage.page(context);
            case ADVANCED:
                return PlayerPages.advanced(context);
            case ABOUT:
                return about(context);
            case ABOUT_CONTRIBUTORS:
                return AboutPeople.contributors(context);
            case ROOT:
            default:
                return root(context);
        }
    }

    private static Page root(Context context) {
        List<SettingsRow> rows = new ArrayList<>();

        // MEETUBE: no account or coffee rows here - the You tab switches accounts, About thanks.
        rows.add(SettingsRow.header(context.getString(R.string.mobile_settings_group_app)));
        // MEETUBE(profiles): not ic_settings_account, the search takes that one for the account row.
        rows.add(SettingsRow.action(R.drawable.ic_mobile_account, context.getString(R.string.profiles_title), null,
                page -> com.newtube.mobile.ui.profiles.ProfilePickerActivity.openFromSettings(page.requireActivity())));
        rows.add(SettingsRow.page(R.drawable.ic_settings_general, context.getString(R.string.mobile_settings_general),
                context.getString(R.string.mobile_settings_general_summary), GENERAL));
        rows.add(SettingsRow.page(R.drawable.ic_settings_customize, context.getString(R.string.mobile_settings_customize),
                context.getString(R.string.mobile_settings_customize_summary), CUSTOMIZE)
                .summary(() -> customizeSummary(context)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_feeds, context.getString(R.string.mobile_settings_feeds),
                context.getString(R.string.mobile_settings_feeds_summary), FEEDS));
        rows.add(SettingsRow.page(R.drawable.ic_settings_privacy, context.getString(R.string.mobile_settings_privacy),
                context.getString(R.string.mobile_settings_privacy_summary), PRIVACY));
        rows.add(SettingsRow.page(R.drawable.ic_nav_downloads_outline, context.getString(R.string.header_downloads),
                context.getString(R.string.mobile_settings_downloads_summary), DOWNLOADS));
        rows.add(SettingsRow.page(R.drawable.ic_about_notifications, context.getString(R.string.mobile_settings_notifications),
                null, NOTIFICATIONS).summary(() -> NotificationPages.summary(context)));
        rows.add(SettingsRow.page(R.drawable.ic_meetune_addon, context.getString(R.string.discord_status), null, DISCORD));

        rows.add(SettingsRow.header(context.getString(R.string.mobile_settings_group_video)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_playback, context.getString(R.string.mobile_settings_playback),
                context.getString(R.string.mobile_settings_playback_summary), PLAYBACK));
        rows.add(SettingsRow.page(R.drawable.ic_player_autoplay, context.getString(R.string.mobile_settings_previews),
                context.getString(R.string.mobile_settings_previews_summary), PREVIEWS));
        rows.add(SettingsRow.page(R.drawable.ic_settings_quality, context.getString(R.string.mobile_settings_quality),
                null, QUALITY).summary(() -> PlayerPages.qualitySummary(context)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_audio, context.getString(R.string.mobile_settings_audio_quality),
                context.getString(R.string.mobile_settings_audio_quality_summary), AUDIO));
        rows.add(SettingsRow.page(R.drawable.ic_settings_captions, context.getString(R.string.mobile_settings_captions),
                context.getString(R.string.mobile_settings_captions_summary), CAPTIONS));
        rows.add(SettingsRow.page(R.drawable.ic_settings_sponsorblock, context.getString(R.string.content_block_provider),
                null, SPONSORBLOCK).summary(() -> PlayerPages.sponsorBlockSummary(context)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_dearrow, context.getString(R.string.dearrow_provider),
                null, DEARROW).summary(() -> PlayerPages.deArrowSummary(context)));

        rows.add(SettingsRow.header(context.getString(R.string.mobile_settings_group_other)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_tv, context.getString(R.string.fhtube_devices),
                context.getString(R.string.fhtube_devices_summary), DEVICES));
        if (com.newtube.mobile.ui.party.Party.READY) rows.add(SettingsRow.action(R.drawable.ic_about_groups, context.getString(R.string.party_title), null,
                page -> com.newtube.mobile.ui.party.PartySheet.show(page.requireContext())));
        rows.add(SettingsRow.page(R.drawable.ic_settings_backup, context.getString(R.string.mobile_settings_backup),
                context.getString(R.string.mobile_settings_backup_summary), BACKUP));
        rows.add(SettingsRow.page(R.drawable.ic_settings_storage, context.getString(R.string.mobile_settings_storage),
                context.getString(R.string.mobile_settings_storage_summary), STORAGE));
        rows.add(SettingsRow.page(R.drawable.ic_settings_battery, context.getString(R.string.mobile_settings_battery),
                null, BATTERY).summary(() -> context.getString(BatterySaver.isManual(context)
                ? R.string.mobile_settings_battery_manual_on : BatterySaver.mode(context) == BatterySaver.LIGHT
                ? R.string.mobile_settings_battery_light : R.string.mobile_settings_battery_keep)));
        rows.add(SettingsRow.page(R.drawable.ic_settings_advanced, context.getString(R.string.mobile_settings_advanced),
                context.getString(R.string.mobile_settings_advanced_summary), ADVANCED));
        rows.add(SettingsRow.page(R.drawable.ic_settings_about, context.getString(R.string.mobile_settings_about),
                versionLine(context), ABOUT));
        // Install on TV lives in About. MEETUNE: the foot of the page switches to MeeTune.
        for (SettingsRow row : rows) { // the top list stays minimal: names only, what is inside shows on the page
            row.summary = null;
        }
        if (!com.newtube.mobile.ui.meetune.MeeTune.off(context)) rows.add(SettingsRow.custom(context.getString(R.string.meetune_link_meetune), (parent, page) -> {
            Context c = parent.getContext();
            while (!(c instanceof android.app.Activity) && c instanceof android.content.ContextWrapper) {
                c = ((android.content.ContextWrapper) c).getBaseContext();
            }
            android.app.Activity activity = (android.app.Activity) c;
            return com.newtube.mobile.ui.meetune.MeeTune.switchLink(activity,
                    activity.getString(R.string.meetune_link_meetune),
                    v -> com.newtube.mobile.ui.meetune.MeeTune.open(activity));
        }));

        return new Page(context.getString(R.string.header_settings), rows);
    }

    /** "Dark theme, tabs, ...": the theme is what people open Customization for most. */
    private static CharSequence customizeSummary(Context context) {
        int theme = ThemeMode.get();
        String themeLabel = context.getString(theme == ThemeMode.LIGHT ? R.string.mobile_settings_theme_light_short
                : theme == ThemeMode.DARK ? R.string.mobile_settings_theme_dark_short : R.string.mobile_settings_theme_system_short);
        return context.getString(R.string.mobile_settings_customize_summary_value, themeLabel);
    }

    private static String versionLine(Context context) {
        return context.getString(R.string.app_name) + " " + AppInfoHelpers.getAppVersionName(context);
    }

    /** FHTUBE: the other FHTubes, on the computer and the TV: linking them, getting them, and what they share. */
    private static Page devices(Context context) {
        List<SettingsRow> rows = new ArrayList<>();
        rows.add(SettingsRow.header(context.getString(R.string.fhtube_devices_link)));
        rows.add(icon(R.drawable.ic_mobile_cast, SettingsRow.action(context.getString(R.string.mobile_cast_link_code),
                context.getString(R.string.fhtube_devices_code), page -> com.newtube.mobile.casting.CastPickerLauncher.open(page.requireActivity(), com.newtube.mobile.casting.CastPickerLauncher::presentPlain))));
        rows.add(SettingsRow.note(context.getString(R.string.fhtube_devices_code_note)));
        rows.add(SettingsRow.header(context.getString(R.string.fhtube_devices_get)));
        String files = context.getString(R.string.mobile_about_repo_url) + "/releases/latest";
        rows.add(icon(R.drawable.ic_settings_general, SettingsRow.action(context.getString(R.string.fhtube_devices_pc),
                context.getString(R.string.fhtube_devices_send), page -> send(page.requireContext(), files + "/download/FHTube-Windows-instalator.exe"))));
        rows.add(icon(R.drawable.ic_settings_tv, SettingsRow.action(context.getString(R.string.fhtube_devices_tv),
                context.getString(R.string.fhtube_devices_send), page -> send(page.requireContext(), files + "/download/FHTube-TV.apk"))));
        rows.add(SettingsRow.note(context.getString(R.string.fhtube_devices_same)));
        return new Page(context.getString(R.string.fhtube_devices), rows);
    }

    /** A download's address to one's own computer or TV: by a message, a mail, Quick Share… */
    private static void send(Context context, String address) {
        context.startActivity(android.content.Intent.createChooser(new android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, address), null));
    }

    private static Page about(Context context) {
        List<SettingsRow> rows = new ArrayList<>();
        rows.add(SettingsRow.custom(context.getString(R.string.mobile_about_dev_name), SettingsPages::aboutCard));

        if (AppUpdatePresenter.isInAppUpdatesDisabled()) {
            // Store build (-Pfdroid): the version stays, the update row and switch go.
            rows.add(icon(R.drawable.ic_mobile_update,
                    SettingsRow.action(context.getString(R.string.mobile_settings_version), versionLine(context), page -> { })));
        } else {
            rows.add(icon(R.drawable.ic_mobile_update, SettingsRow.action(context.getString(R.string.check_for_updates),
                    versionLine(context), page -> AppUpdatePresenter.instance(page.requireContext()).start(true))));
            AppUpdateChecker checker = new AppUpdateChecker(context, null);
            rows.add(icon(R.drawable.ic_about_notifications, SettingsRow.toggle(context.getString(R.string.check_updates_auto),
                    context.getString(R.string.mobile_settings_update_notify_summary),
                    checker::isUpdateCheckEnabled, on -> {
                        checker.setUpdateCheckEnabled(on);
                        // MEETUBE(update notify): the background check follows this switch
                        com.newtube.mobile.update.UpdateNotifyWorker.schedule(context);
                    })));
            // MEETUBE(update pop-up): "Don't ask again" on the pop-up turns this off.
            com.newtube.mobile.update.AppUpdates updates = com.newtube.mobile.update.AppUpdates.instance(context);
            rows.add(icon(R.drawable.ic_about_campaign, SettingsRow.toggle(context.getString(R.string.mobile_settings_update_prompt),
                    context.getString(R.string.mobile_settings_update_prompt_summary),
                    () -> !updates.isPromptOff(), on -> updates.setPromptOff(!on))));
        }

        rows.add(SettingsRow.divider());
        // FHTUBE: the GPL asks for the original authors' credits to stay in the app.
        rows.add(SettingsRow.page(R.drawable.ic_about_handshake, context.getString(R.string.mobile_about_contributors_built_on),
                "MeeTube, SmartTube, NewTube", ABOUT_CONTRIBUTORS));
        String repo = context.getString(R.string.mobile_about_repo_url);
        if (!repo.isEmpty()) {
            rows.add(icon(R.drawable.ic_about_code, SettingsRow.action(context.getString(R.string.about_source_code),
                    repo.replace("https://", ""), page -> Utils.openLinkExt(page.requireContext(), repo))));
        }
        rows.add(icon(R.drawable.ic_about_gavel, SettingsRow.action(context.getString(R.string.about_license),
                context.getString(R.string.about_license_name),
                page -> Utils.openLinkExt(page.requireContext(), context.getString(R.string.about_license_url)))));

        return new Page(context.getString(R.string.about_app, context.getString(R.string.app_name)), rows);
    }

    /** MEETUBE(about): an About row's icon, in the same glass bead as the top level's. */
    private static SettingsRow icon(@androidx.annotation.DrawableRes int icon, SettingsRow row) {
        row.icon = icon;
        return row;
    }

    /** FHTUBE(about): logo, name and the buttons whose address is filled in (res/values/brand.xml). */
    private static android.view.View aboutCard(@NonNull android.view.ViewGroup parent, @NonNull SettingsAdapter.Listener page) {
        Context context = parent.getContext();
        android.view.View card = android.view.LayoutInflater.from(context)
                .inflate(R.layout.item_mobile_about_header, parent, false);
        link(card, R.id.about_handle, R.string.mobile_about_dev_url,
                v -> Utils.openLinkExt(context, context.getString(R.string.mobile_about_dev_url)));
        link(card, R.id.about_star, R.string.mobile_about_repo_url, v -> AboutShareRows.star(context));
        link(card, R.id.about_share, R.string.mobile_about_site_url, v -> AboutShareRows.share(context));
        card.findViewById(R.id.about_log).setOnClickListener(v -> com.newtube.mobile.ui.common.ReportForm.show(context));
        TiltParallax.attach((android.view.ViewGroup) card, card.findViewById(R.id.about_avatar), card.findViewById(R.id.about_name),
                card.findViewById(R.id.about_handle), card.findViewById(R.id.about_buttons));
        return card;
    }

    private static void link(android.view.View card, int id, int url, android.view.View.OnClickListener open) {
        android.view.View view = card.findViewById(id);
        view.setVisibility(card.getContext().getString(url).isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        view.setOnClickListener(open);
    }
}
