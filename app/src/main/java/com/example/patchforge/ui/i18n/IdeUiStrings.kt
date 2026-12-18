package com.example.patchforge.ui.i18n

import com.example.patchforge.guide.GuideLanguage

/**
 * Centralized UI localization registry for CodeForge IDE (Stage 16.1).
 *
 * - Strictly ZERO raw Unicode emojis (use Material 3 vector icons in Composables).
 * - All Odia strings are strictly UTF-8 NFC normalized (preserving ZWJ `\u200D` & ZWNJ `\u200C`).
 * - Supports `ODIA`, `ENGLISH`, and `BILINGUAL` cleanly without button truncation on 360dp–411dp phones.
 */
enum class IdeStrKey(
    val en: String,
    val odia: String
) {
    // ── Common Actions ──
    CANCEL("Cancel", "ବାତିଲ୍"),
    CLOSE("Close", "ବନ୍ଦ କରନ୍ତୁ"),
    SAVE("Save", "ସେଭ୍ କରନ୍ତୁ"),
    APPLY_AND_SAVE("Apply & Save", "ଲାଗୁ ଓ ସେଭ୍ କରନ୍ତୁ"),
    CLEAR("Clear", "ସଫା କରନ୍ତୁ"),
    CLEAR_ALL("Clear All", "ସବୁ ସଫା କରନ୍ତୁ"),
    SEARCH("Search", "ଖୋଜନ୍ତୁ"),
    REPLACE("Replace", "ବଦଳାନ୍ତୁ"),
    REPLACE_ALL("Replace All", "ସବୁ ବଦଳାନ୍ତୁ"),
    BROWSE_FILES("Browse Files", "ଫାଇଲ୍ ଖୋଜନ୍ତୁ"),
    SHARE("Share", "ସେୟାର୍ କରନ୍ତୁ"),
    ACTIVE("Active", "ସକ୍ରିୟ"),
    ONLINE("Online", "ଅନଲାଇନ୍"),
    OFFLINE("Offline", "ଅଫଲାଇନ୍"),
    LIGHT("Light", "ଲାଇଟ୍"),
    DARK("Dark", "ଡାର୍କ"),

    // ── Top Bar & Overflow Menu ──
    MENU_TOOLS_HUB("Tools Hub", "ଟୁଲ୍ସ୍ ହବ୍"),
    MENU_THEME_STUDIO("Theme Studio", "ଥିମ୍ ଷ୍ଟୁଡିଓ"),
    MENU_SETTINGS_HUB("Settings Hub", "ସେଟିଂସ୍ ହବ୍"),
    MENU_AUTOPILOT_HUB("1-Click Autopilot", "୧-କ୍ଲିକ୍ ଅଟୋପାଇଲଟ୍"),
    MENU_GITHUB_SYNC_PUSH("GitHub Sync & Push", "GitHub ସିଙ୍କ୍ ଓ ପୁସ୍"),
    MENU_PLUGIN_STORE("Plugin Store", "ପ୍ଲଗିନ୍ ଷ୍ଟୋର୍"),
    MENU_GITHUB_LIVE("GitHub Live", "GitHub ଲାଇଭ୍"),
    MENU_REMOTE_SFTP("Remote FTP / SFTP", "ରିମୋଟ୍ FTP / SFTP"),
    MENU_TERMINAL("Terminal", "ଟର୍ମିନାଲ୍"),
    MENU_WELCOME_HOME("Welcome Home", "ସ୍ୱାଗତ ହୋମ୍"),
    MENU_FILE_BROWSER("File Browser", "ଫାଇଲ୍ ବ୍ରାଉଜର୍"),
    MENU_WORKFLOW_PACKS("Workflow Packs", "ୱାର୍କଫ୍ଲୋ ପ୍ୟାକ୍"),
    MENU_NEW_FILE("New File", "ନୂଆ ଫାଇଲ୍"),
    MENU_EXPORT_ZIP("Export Project ZIP", "ପ୍ରୋଜେକ୍ଟ ZIP ଏକ୍ସପୋର୍ଟ"),
    MENU_OPEN_RECENT("Open Recent / Find File", "ନିକଟସ୍ଥ / ଫାଇଲ୍ ଖୋଜନ୍ତୁ"),
    MENU_PRO_BUILD_DASHBOARD("Pro Build Dashboard", "ପ୍ରୋ ବିଲ୍ଡ୍ ଡ୍ୟାସବୋର୍ଡ"),
    MENU_DIRECT_OFFLINE_BUILD("Direct Offline Build", "ସିଧା ଅଫଲାଇନ୍ ବିଲ୍ଡ"),
    MENU_LIVE_LOGCAT("Live Logcat", "ଲାଇଭ୍ Logcat"),
    MENU_PERFORMANCE_AUDIT("Performance Audit", "ପର୍ଫରମାନ୍ସ ଅଡିଟ୍"),
    MENU_RUNNING_PROCESSES("Running Processes", "ଚାଲୁଥିବା ପ୍ରୋସେସ୍"),
    MENU_RELEASE_HELPER("Release Helper", "ରିଲିଜ୍ ହେଲ୍ପର୍"),
    MENU_PROJECT_WIZARD("New Project Wizard", "ନୂଆ ପ୍ରୋଜେକ୍ଟ ୱିଜାର୍ଡ"),
    MENU_APP_ICON_GEN("App Icon Generator", "ଆପ୍ ଆଇକନ୍ ଜେନେରେଟର୍"),
    MENU_FEATURE_STORE("Feature & Snippet Store", "ଫିଚର୍ ଓ ସ୍ନିପେଟ୍ ଷ୍ଟୋର୍"),
    MENU_PLUGINS("Build Plugins", "ବିଲ୍ଡ୍ ପ୍ଲଗିନ୍ସ"),
    MENU_BUILD_CONSOLE("Build Console", "ବିଲ୍ଡ୍ କନସୋଲ୍"),
    MENU_BUILD_CONSOLE_LIVE("Build Console (Live)", "ବିଲ୍ଡ୍ କନସୋଲ୍ (ଲାଇଭ୍)"),
    MENU_SELECTION_TOOLS("Selection & Split Tools", "ସିଲେକ୍ସନ୍ ଓ ସ୍ପ୍ଲିଟ୍ ଟୁଲ୍ସ୍"),
    MENU_IMPORT_ZIP("Import ZIP Project", "ZIP ପ୍ରୋଜେକ୍ଟ ଇମ୍ପୋର୍ଟ"),
    MENU_IMPORT_FOLDER("Import Folder", "ଫୋଲ୍ଡର୍ ଇମ୍ପୋର୍ଟ"),

    // ── Left Activity Rail & Explorer Drawer ──
    RAIL_HOME("Home", "ହୋମ୍"),
    RAIL_FILES("Files", "ଫାଇଲ୍ସ"),
    RAIL_SEARCH("Search", "ଖୋଜନ୍ତୁ"),
    RAIL_AI_PATCH("AI Patch", "AI ପ୍ୟାଚ୍"),
    RAIL_TOOLS("Tools", "ଟୁଲ୍ସ୍"),
    RAIL_ALERTS("Alerts", "ଆଲର୍ଟ"),
    SEARCH_IN_FILES_TITLE("Search in Files", "ଫାଇଲ୍ ଭିତରେ ଖୋଜନ୍ତୁ"),
    SEARCH_PLACEHOLDER("Search text or regex...", "ଟେକ୍ସଟ୍ କିମ୍ବା regex ଖୋଜନ୍ତୁ..."),
    REPLACE_PLACEHOLDER("Replacement text...", "ବଦଳାଇବା ଟେକ୍ସଟ୍..."),
    INCLUDE_EXCLUDE_HEADER("Exclude / Include", "ବାଦ୍ / ଅନ୍ତର୍ଭୁକ୍ତ"),
    INCLUDE_PLACEHOLDER("Include globs (e.g. *.kt, *.xml)", "ଅନ୍ତର୍ଭୁକ୍ତ (ଯଥା *.kt, *.xml)"),
    EXCLUDE_PLACEHOLDER("Exclude globs (e.g. build/**, *.png)", "ବାଦ୍ ଦିଅନ୍ତୁ (ଯଥା build/**, *.png)"),
    REPLACE_ALL_CONFIRM_TITLE("Replace All Across Project?", "ସବୁ ଫାଇଲ୍‌ରେ ବଦଳାଇବେ କି?"),
    FOLDER_OPEN_TERMINAL("Open in Terminal", "ଟର୍ମିନାଲ୍‌ରେ ଖୋଲନ୍ତୁ"),
    FOLDER_INSERT_FILE("Insert File (From Phone)", "ଫୋନ୍‌ରୁ ଫାଇଲ୍ ଯୋଡ଼ନ୍ତୁ"),
    FOLDER_COLLAPSE_ALL("Collapse All Folders", "ସବୁ ଫୋଲ୍ଡର୍ ବନ୍ଦ କରନ୍ତୁ"),
    FILE_PROPERTIES("File Properties", "ଫାଇଲ୍ ବିବରଣୀ"),

    // ── Welcome Home Screen ──
    WELCOME_RECENT_FILES("Recent Files", "ନିକଟସ୍ଥ ଫାଇଲ୍"),
    WELCOME_RECENT_PROJECTS("Recent Projects", "ନିକଟସ୍ଥ ପ୍ରୋଜେକ୍ଟ"),
    WELCOME_NEW_FILE("New File", "ନୂଆ ଫାଇଲ୍"),
    WELCOME_OPEN_TERMINAL("Terminal", "ଟର୍ମିନାଲ୍"),
    WELCOME_TOOLS_HUB("Tools Hub", "ଟୁଲ୍ସ୍ ହବ୍"),
    WELCOME_THEME_STUDIO("Theme Studio", "ଥିମ୍ ଷ୍ଟୁଡିଓ"),
    WELCOME_SETTINGS("Settings", "ସେଟିଂସ୍"),
    WELCOME_NO_RECENT_FILES("No recent files yet.", "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି ନିକଟସ୍ଥ ଫାଇଲ୍ ନାହିଁ।"),
    WELCOME_NO_RECENT_PROJECTS("No recent projects yet.", "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି ନିକଟସ୍ଥ ପ୍ରୋଜେକ୍ଟ ନାହିଁ।"),

    // ── Settings Hub ──
    SETTINGS_TITLE("Settings Hub", "ସେଟିଂସ୍ ହବ୍"),
    SETTINGS_SUBTITLE("Appearance, Editor, Terminal, Guides & Safe JSON Backup", "ଥିମ୍, ଏଡିଟର୍, ଟର୍ମିନାଲ୍, ଭାଷା ଓ settings.json ବ୍ୟାକଅପ୍"),
    SETTINGS_SEC_APPEARANCE("Appearance & Theme", "ରୂପରେଖ ଓ ଥିମ୍"),
    SETTINGS_SEC_EDITOR("Editor Settings", "ଏଡିଟର୍ ସେଟିଂସ୍"),
    SETTINGS_SEC_TERMINAL("Terminal Settings", "ଟର୍ମିନାଲ୍ ସେଟିଂସ୍"),
    SETTINGS_SEC_GUIDES_LANG("General, Guides & Language", "ସାଧାରଣ, ଗାଇଡ୍ ଓ ଭାଷା"),
    SETTINGS_SEC_BACKUP("Backup & Advanced", "ବ୍ୟାକଅପ୍ ଓ ଆଡଭାନ୍ସଡ୍"),
    SETTINGS_OPEN_THEME_STUDIO("Open Theme Studio", "ଥିମ୍ ଷ୍ଟୁଡିଓ ଖୋଲନ୍ତୁ"),
    SETTINGS_AUTOSAVE_TITLE("Autosave Active File", "ସକ୍ରିୟ ଫାଇଲ୍ ଅଟୋସେଭ୍"),
    SETTINGS_FORMAT_ON_SAVE_TITLE("Format on Save", "ସେଭ୍ ବେଳେ ଅଟୋ-ଫର୍ମାଟ୍"),
    SETTINGS_FORMAT_ON_SAVE_SUB("Cleanly format indentation when saving", "ସେଭ୍ କରିବା ବେଳେ କୋଡ୍ ଅଟୋ-ଫର୍ମାଟ୍ କରନ୍ତୁ"),
    SETTINGS_WORD_WRAP_TITLE("Word Wrap", "ୱାର୍ଡ ରାପ୍"),
    SETTINGS_WORD_WRAP_SUB("Wrap long code lines inside screen width", "ଲମ୍ବା ଲାଇନ୍‌କୁ ସ୍କ୍ରିନ୍ ଭିତରେ ଭାଙ୍ଗି ଦେଖାନ୍ତୁ"),
    SETTINGS_EDITOR_FONT_SIZE("Editor Font Size", "ଏଡିଟର୍ ଫଣ୍ଟ ସାଇଜ୍"),
    SETTINGS_TAB_SIZE("Tab Size", "ଟ୍ୟାବ୍ ସାଇଜ୍"),
    SETTINGS_SPACES_UNIT("spaces", "ସ୍ପେସ୍"),
    SETTINGS_SHOW_SPACES_TITLE("Show Spaces / Whitespace", "ସ୍ପେସ୍ ଓ ହ୍ୱାଇଟସ୍ପେସ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_SHOW_SPACES_SUB("Render faint whitespace dots for indentation debugging", "ଇଣ୍ଡେଣ୍ଟେସନ୍ ଯାଞ୍ଚ ପାଇଁ ହାଲୁକା ସ୍ପେସ୍ ଡଟ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_INDENT_GUIDES_TITLE("Show Indent Guides", "ଇଣ୍ଡେଣ୍ଟ ଗାଇଡ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_INDENT_GUIDES_SUB("Draw subtle vertical guide lines for nested blocks", "କୋଡ୍ ବ୍ଲକ୍ ପାଇଁ ହାଲୁକା ଲମ୍ବ ଗାଇଡ୍ ଲାଇନ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_RAINBOW_BRACKETS_TITLE("Rainbow Brackets", "ରେନବୋ ବ୍ରାକେଟ୍"),
    SETTINGS_RAINBOW_BRACKETS_SUB("Color-match nested (), [], and {} pairs", "(), [] ଓ {} ଯୋଡ଼ିକୁ ଅଲଗା ରଙ୍ଗରେ ଚିହ୍ନଟ କରନ୍ତୁ"),
    SETTINGS_COLOR_CHIPS_TITLE("Inline Color Chips", "ଇନଲାଇନ୍ ରଙ୍ଗ ଚିପ୍"),
    SETTINGS_COLOR_CHIPS_SUB("Show clickable color swatches for #HEX / 0xAARRGGBB literals", "#HEX ଓ 0xAARRGGBB ରଙ୍ଗ ପାଖରେ କ୍ଲିକ୍ ଯୋଗ୍ୟ ସ୍ୱାଚ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_EMMET_TITLE("Emmet Abbreviations", "Emmet ସର୍ଟକଟ୍"),
    SETTINGS_EMMET_SUB("Expand !, ul>li*3, div.card in HTML/XML/JSX", "HTML/XML/JSX ରେ !, ul>li*3 ତୁରନ୍ତ ବିସ୍ତାର କରନ୍ତୁ"),
    SETTINGS_TAG_RENAME_TITLE("Tag Auto-Rename", "ଟ୍ୟାଗ୍ ଅଟୋ-ରିନେମ୍"),
    SETTINGS_TAG_RENAME_SUB("Quick paired opening & closing tag rename in HTML/XML", "HTML/XML ରେ ଆରମ୍ଭ ଓ ଶେଷ ଟ୍ୟାଗ୍ ଏକାସାଙ୍ଗରେ ବଦଳାନ୍ତୁ"),
    SETTINGS_TERMINAL_FONT_SIZE("Terminal Font Size", "ଟର୍ମିନାଲ୍ ଫଣ୍ଟ ସାଇଜ୍"),
    SETTINGS_CURSOR_STYLE("Cursor Style", "କର୍ସର୍ ଷ୍ଟାଇଲ୍"),
    SETTINGS_CONFIRM_TERMINAL_TITLE("Confirm Before Closing Shell", "ଟର୍ମିନାଲ୍ ବନ୍ଦ ପୂର୍ବରୁ ନିଶ୍ଚିତ କରନ୍ତୁ"),
    SETTINGS_CONFIRM_TERMINAL_SUB("Prevent accidental loss of active terminal sessions", "ଚାଲୁଥିବା ଟର୍ମିନାଲ୍ ଟ୍ୟାବ୍ ଭୁଲରେ ବନ୍ଦ ହେବାରୁ ରକ୍ଷା କରନ୍ତୁ"),
    SETTINGS_CONFIRM_EXIT_TITLE("Confirm Before Exit", "ଆପ୍ ବନ୍ଦ ପୂର୍ବରୁ ନିଶ୍ଚିତ କରନ୍ତୁ"),
    SETTINGS_CONFIRM_EXIT_SUB("Ask before closing CodeForge IDE on system Back press", "ବ୍ୟାକ୍ ବଟନ୍ ଦବାଇଲେ CodeForge IDE ବନ୍ଦ କରିବା ପୂର୍ବରୁ ପଚାରନ୍ତୁ"),
    SETTINGS_GUIDE_LANGUAGE("App & Guide Language", "ଆପ୍ ଓ ଗାଇଡ୍ ଭାଷା"),
    SETTINGS_SHOW_TIPS_TITLE("Show Step-by-Step Guide Strips", "ଷ୍ଟେପ୍-ବାଇ-ଷ୍ଟେପ୍ ଟିପ୍ସ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_SHOW_TIPS_SUB("Display friendly 1-line next-step tips on key screens", "ପ୍ରତି ମୁଖ୍ୟ ସ୍କ୍ରିନ୍‌ରେ ସହାୟକ ଟିପ୍ସ୍ ଦେଖାନ୍ତୁ"),
    SETTINGS_DISMISSED_BANNERS("Dismissed guide banners", "ଲୁଚାଯାଇଥିବା ଗାଇଡ୍ ବ୍ୟାନର୍"),
    SETTINGS_SHOW_ALL_AGAIN("Show All Again", "ସବୁ ପୁଣି ଦେଖାନ୍ତୁ"),
    SETTINGS_SECURITY_NOTE(
        "Security Guarantee: GitHub PATs, FTP/SFTP passwords, SSH keys, and App Lock PINs are NEVER exported to settings.json.",
        "ସୁରକ୍ଷା ନିୟମ: settings.json ରେ କେବେ ବି GitHub PAT, ପାସୱାର୍ଡ, SSH Key କିମ୍ବା App Lock PIN ସେଭ୍ ହୁଏ ନାହିଁ।"
    ),
    SETTINGS_BACKUP("Backup", "ବ୍ୟାକଅପ୍"),
    SETTINGS_RESTORE("Restore", "ରିଷ୍ଟୋର୍"),
    SETTINGS_EDIT_JSON_DIRECT("Edit settings.json Directly", "settings.json ସିଧା ଏଡିଟ୍ କରନ୍ତୁ"),
    SETTINGS_RESTORE_DEFAULTS("Restore Default Settings", "ଡିଫଲ୍ଟ ସେଟିଂସ୍ ଫେରାଇ ଆଣନ୍ତୁ"),
    SETTINGS_EDIT_JSON_TITLE("Edit settings.json", "settings.json ଏଡିଟ୍ କରନ୍ତୁ"),
    SETTINGS_RESTORE_DEFAULTS_TITLE("Restore Default Settings?", "ଡିଫଲ୍ଟ ସେଟିଂସ୍ ଫେରାଇ ଆଣିବେ କି?"),
    SETTINGS_RESTORE_DEFAULTS_BODY(
        "Reset Theme, Editor, and Terminal preferences to factory defaults? Your project files, GitHub login, and security keys remain untouched.",
        "ଏହା ଥିମ୍, ଏଡିଟର୍ ଓ ଟର୍ମିନାଲ୍ ସେଟିଂସ୍‌କୁ ଡିଫଲ୍ଟ ଅବସ୍ଥାକୁ ଫେରାଇ ଆଣିବ। ଆପଣଙ୍କ ପ୍ରୋଜେକ୍ଟ ଫାଇଲ୍ ଓ GitHub ଲଗଇନ୍ ସୁରକ୍ଷିତ ରହିବ।"
    ),

    // ── Theme Studio ──
    THEME_STUDIO_TITLE("Theme Studio", "ଥିମ୍ ଷ୍ଟୁଡିଓ"),
    THEME_STUDIO_SUBTITLE("Customize App, Editor & Terminal palettes live", "ଆପ୍, ଏଡିଟର୍ ଓ ଟର୍ମିନାଲ୍ ରଙ୍ଗ ଲାଇଭ୍ ବଦଳାନ୍ତୁ"),
    THEME_TAB_APP("App", "ଆପ୍"),
    THEME_TAB_EDITOR("Editor", "ଏଡିଟର୍"),
    THEME_TAB_TERMINAL("Terminal", "ଟର୍ମିନାଲ୍"),
    THEME_LIVE_PREVIEW("Live Preview", "ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ"),
    THEME_SYNC_ALL("Sync All to This Theme", "ସବୁଥିରେ ଏହି ଥିମ୍ ଲାଗୁ କରନ୍ତୁ"),

    // ── Tools Hub ──
    TOOLS_HUB_TITLE("Tools Hub", "ଟୁଲ୍ସ୍ ହବ୍"),
    TOOLS_HUB_SUBTITLE("All IDE tools organized into 5 clear categories", "ସବୁ IDE ଟୁଲ୍ ୫ଟି ସହଜ ବିଭାଗରେ ସଜାଯାଇଛି"),
    TOOLS_SEARCH_PLACEHOLDER("Search tools (APK, GitHub, Theme, SVG...)", "ଟୁଲ୍ ଖୋଜନ୍ତୁ (APK, GitHub, ଥିମ୍, SVG...)"),
    TOOLS_EMPTY_RESULTS("No matching tools found.", "କୌଣସି ଟୁଲ୍ ମିଳିଲା ନାହିଁ।"),
    TOOLS_CAT_AI("AI & Smart Editing", "AI ଓ ସ୍ମାର୍ଟ ଏଡିଟିଂ"),
    TOOLS_CAT_BUILD("Build & Run", "ବିଲ୍ଡ୍ ଓ ରନ୍ (APK / AAB)"),
    TOOLS_CAT_PREVIEW("Live Preview & Design", "ଲାଇଭ୍ ପ୍ରିଭ୍ୟୁ ଓ ଡିଜାଇନ୍"),
    TOOLS_CAT_CLOUD("Cloud, Remote & Plugins", "କ୍ଲାଉଡ୍, ରିମୋଟ୍ ଓ ପ୍ଲଗିନ୍ସ"),
    TOOLS_CAT_SYSTEM("Terminal & System", "ଟର୍ମିନାଲ୍ ଓ ସିଷ୍ଟମ୍"),

    // ── Compose Wireframe Preview ──
    COMPOSE_PREVIEW_TITLE("Compose Wireframe Preview", "Compose ୱାୟାରଫ୍ରେମ୍ ପ୍ରିଭ୍ୟୁ"),
    COMPOSE_PREVIEW_ONE_CLICK_APK("1-Click Test APK", "୧-କ୍ଲିକ୍ ଟେଷ୍ଟ APK"),
    COMPOSE_PREVIEW_OFFLINE_NOTICE(
        "Offline static layout wireframe — run 1-Click Test APK for live animations, C++, and app logic.",
        "ଅଫଲାଇନ୍ ଷ୍ଟାଟିକ୍ ଲେଆଉଟ୍ ୱାୟାରଫ୍ରେମ୍ — ଅସଲି ଆନିମେସନ୍, C++ ଓ ଲଜିକ୍ ପାଇଁ ୧-କ୍ଲିକ୍ ଟେଷ୍ଟ APK ଚଳାନ୍ତୁ।"
    ),
    COMPOSE_PREVIEW_SMALL("Small 360dp", "ଛୋଟ 360dp"),
    COMPOSE_PREVIEW_PHONE("Phone 411dp", "ଫୋନ୍ 411dp"),
    COMPOSE_PREVIEW_TABLET("Tablet 800dp", "ଟ୍ୟାବଲେଟ୍ 800dp"),
    COMPOSE_PREVIEW_EMPTY("No Compose UI nodes parsed for preview.", "ପ୍ରିଭ୍ୟୁ ପାଇଁ କୌଣସି Compose UI ନୋଡ୍ ମିଳିଲା ନାହିଁ।"),

    // ── AI Patcher Full Screen ──
    AI_PATCHER_TITLE("AI Patcher", "AI ପ୍ୟାଚର୍"),
    AI_PATCHER_PASTE_HEADER("Paste AI Output", "AI କୋଡ୍ ପେଷ୍ଟ କରନ୍ତୁ"),
    AI_PATCHER_PASTE_PLACEHOLDER(
        "Paste Gemini/ChatGPT Find/Replace (with or without ```) or Unified Diff...",
        "Gemini/ChatGPT ର Find/Replace (``` ଥାଉ ବା ନ ଥାଉ) କିମ୍ବା Unified Diff ପେଷ୍ଟ କରନ୍ତୁ..."
    ),
    AI_PATCHER_PASTE_AND_EXTRACT("Paste & Extract", "ପେଷ୍ଟ ଓ ଏକ୍ସଟ୍ରାକ୍ଟ"),
    AI_PATCHER_EXTRACT("Auto-Extract", "ଅଟୋ-ଏକ୍ସଟ୍ରାକ୍ଟ"),
    AI_PATCHER_APPLY_ALL("Apply All", "ସବୁ ଲାଗୁ କରନ୍ତୁ"),
    AI_PATCHER_FLEXIBLE_INDENT("Flexible Indent", "ଫ୍ଲେକ୍ସିବଲ୍ ଇଣ୍ଡେଣ୍ଟ"),
    AI_PATCHER_ALREADY_APPLIED(
        "Already Applied — Replace code is already present in target file.",
        "ଏହି ଚଙ୍କ୍ ଫାଇଲ୍‌ରେ ଆଗରୁ ହିଁ ଆପ୍ଲାଏ ହୋଇସାରିଛି।"
    ),
    AI_PATCHER_COPY_ERROR("Copy Error for Gemini", "Gemini ପାଇଁ ତ୍ରୁଟି କପି କରନ୍ତୁ"),
    AI_PATCHER_SELECT_FILE("Select target file...", "ଫାଇଲ୍ ବାଛନ୍ତୁ..."),
    AI_PATCHER_UNDO_SAFE("1-Tap Atomic Undo ready", "୧-ଟ୍ୟାପ୍ ଅଟୋମିକ୍ Undo ପ୍ରସ୍ତୁତ"),

    // ── Confirm Dialogs (Stage 16.1 Fix 6) ──
    CONFIRM_CLOSE_TERMINAL_TITLE("Close Terminal Session?", "ଟର୍ମିନାଲ୍ ଟ୍ୟାବ୍ ବନ୍ଦ କରିବେ କି?"),
    CONFIRM_CLOSE_TERMINAL_BODY(
        "Closing this tab will stop any running command in this shell session.",
        "ଏହି ଟ୍ୟାବ୍ ବନ୍ଦ କଲେ ଚାଲୁଥିବା ଟର୍ମିନାଲ୍ କମାଣ୍ଡ ବନ୍ଦ ହୋଇଯିବ।"
    ),
    CONFIRM_CLOSE_TERMINAL_ACTION("Close Terminal", "ଟର୍ମିନାଲ୍ ବନ୍ଦ କରନ୍ତୁ"),
    CONFIRM_EXIT_APP_TITLE("Exit CodeForge IDE?", "CodeForge IDE ବନ୍ଦ କରିବେ କି?"),
    CONFIRM_EXIT_APP_BODY_CLEAN(
        "All open files are saved. Do you want to close CodeForge IDE?",
        "ସବୁ ଖୋଲା ଫାଇଲ୍ ସେଭ୍ ଅଛି। ଆପଣ CodeForge IDE ବନ୍ଦ କରିବାକୁ ଚାହୁଁଛନ୍ତି କି?"
    ),
    CONFIRM_EXIT_APP_ACTION("Exit", "ବାହାରକୁ ଯାଆନ୍ତୁ"),

    // ── Stage 16.2 Streamlined Overflow Import Picker ──
    MENU_IMPORT_PROJECT("Import ZIP / Folder", "ZIP / ଫୋଲ୍ଡର୍ ଇମ୍ପୋର୍ଟ"),
    IMPORT_PROJECT_DIALOG_TITLE("Import Project", "ପ୍ରୋଜେକ୍ଟ ଇମ୍ପୋର୍ଟ କରନ୍ତୁ"),
    IMPORT_PROJECT_DIALOG_SUB(
        "Choose how you want to import your Android or web project:",
        "ଆପଣଙ୍କ ପ୍ରୋଜେକ୍ଟ କିପରି ଇମ୍ପୋର୍ଟ କରିବେ ବାଛନ୍ତୁ:"
    ),

    // ── Stage 17 Direct Fast Offline Build (No Gradle) ──
    DIRECT_BUILD_TITLE("Direct Fast Offline Build (No Gradle)", "ସିଧା ଦ୍ରୁତ ଅଫଲାଇନ୍ ବିଲ୍ଡ (Gradle ବିନା)"),
    DIRECT_BUILD_SUBTITLE(
        "Compile pure Java/Kotlin/XML Android apps offline using AAPT2, D8, and bundletool without Gradle overhead.",
        "Gradle ବିନା ସିଧା AAPT2, D8 ଓ bundletool ଦ୍ୱାରା ଅଫଲାଇନ୍ APK ଏବଂ Play Store .aab ତିଆରି କରନ୍ତୁ।"
    ),
    DIRECT_BUILD_ELIGIBLE_BADGE("Direct Fast Ready", "ସିଧା ବିଲ୍ଡ ପାଇଁ ପ୍ରସ୍ତୁତ"),
    DIRECT_BUILD_NEEDS_CLOUD_BADGE("Needs Gradle / Cloud", "Gradle / କ୍ଲାଉଡ୍ ଦରକାର"),
    DIRECT_BUILD_BTN_APK("Build Offline APK", "ଅଫଲାଇନ୍ APK ତିଆରି"),
    DIRECT_BUILD_BTN_AAB("Build Play Store .aab", "Play Store .aab ତିଆରି"),
    DIRECT_BUILD_BTN_CLOUD_FALLBACK("Use 1-Click Cloud Build", "୧-କ୍ଲିକ୍ କ୍ଲାଉଡ୍ ବିଲ୍ଡ ଚଲାନ୍ତୁ"),
    DIRECT_BUILD_BTN_GRADLE_FALLBACK("Use On-Device Gradle", "ଫୋନ୍ Gradle ବ୍ୟବହାର କରନ୍ତୁ"),
    DIRECT_BUILD_CHIP_JDK("JDK 17", "JDK 17 (ଜାଭା)"),
    DIRECT_BUILD_CHIP_SDK("AAPT2 + D8", "AAPT2 + D8 (ଟୁଲ୍ସ)"),
    DIRECT_BUILD_CHIP_BUNDLETOOL("bundletool.jar", "bundletool.jar (ବଣ୍ଡଲ୍)"),
    DIRECT_BUILD_READY("Ready", "ପ୍ରସ୍ତୁତ"),
    DIRECT_BUILD_SETUP("Setup", "ସେଟଅପ୍"),
    DIRECT_BUILD_IMPORT("Import", "ଇମ୍ପୋର୍ଟ"),
    DIRECT_BUILD_PASS_DIALOG_TITLE("Sign Direct Release Build", "ରିଲିଜ୍ ବିଲ୍ଡ ସାଇନ୍ କରନ୍ତୁ"),
    DIRECT_BUILD_PASS_DIALOG_BODY(
        "Enter your keystore passwords (never saved to disk or shown in logs). Play Store .aab is signed with jarsigner (SHA256withRSA).",
        "ଆପଣଙ୍କ Keystore ପାସୱାର୍ଡ ଦିଅନ୍ତୁ (ଏହା କେବେ ସେଭ୍ ବା ଲଗ୍ ହୁଏ ନାହିଁ)। Play Store .aab କେବଳ jarsigner ଦ୍ୱାରା ସାଇନ୍ ହୁଏ।"
    ),
    DIRECT_BUILD_STORE_PASS("Keystore Password", "Keystore ପାସୱାର୍ଡ"),
    DIRECT_BUILD_KEY_PASS("Key Password", "Key ପାସୱାର୍ଡ"),
    DIRECT_BUILD_START_SIGN("Start Signed Build", "ସାଇନ୍ ଓ ବିଲ୍ଡ ଆରମ୍ଭ କରନ୍ତୁ"),

    // ── Stage 18 AI Studio-Style GitHub Sync, Visual Diff & Atomic Push ──
    GH_SYNC_TITLE("GitHub Sync", "GitHub ସିଙ୍କ୍"),
    GH_SYNC_SUBTITLE("Atomic multi-file push, pull & visual diff", "ଏକାଧିକ ଫାଇଲ୍‌ର ଅଟୋମିକ୍ ପୁସ୍, ପୁଲ୍ ଓ ଭିଜୁଆଲ୍ ଡିଫ୍"),
    GH_SYNC_ACCOUNT_SECTION("GitHub account", "GitHub ଆକାଉଣ୍ଟ"),
    GH_SYNC_SIGN_IN_BTN("Sign in to GitHub", "GitHub ରେ ସାଇନ୍-ଇନ୍ କରନ୍ତୁ"),
    GH_SYNC_SWITCH_ACCOUNT("Switch / Manage Account", "ଆକାଉଣ୍ଟ ବଦଳାନ୍ତୁ / ପରିଚାଳନା"),
    GH_SYNC_REPO_SECTION("Repository", "ରିପୋଜିଟୋରୀ"),
    GH_SYNC_CONNECT_EXISTING("Connect Existing Repository", "ପୁରୁଣା ରିପୋଜିଟୋରୀ ଯୋଡ଼ନ୍ତୁ"),
    GH_SYNC_CREATE_PRIVATE("Create New Private Repo & Connect", "ନୂଆ ପ୍ରାଇଭେଟ୍ ରିପୋ ତିଆରି ଓ ଯୋଡ଼ନ୍ତୁ"),
    GH_SYNC_STATUS_IN_SYNC(
        "GitHub & CodeForge IDE are currently in sync",
        "GitHub ଓ CodeForge IDE ବର୍ତ୍ତମାନ ସମ୍ପୂର୍ଣ୍ଣ ସିଙ୍କ୍ ଅଛି"
    ),
    GH_SYNC_STATUS_IN_SYNC_HINT(
        "Code in GitHub & CodeForge IDE are the same",
        "GitHub ଏବଂ CodeForge IDE ରେ ଥିବା କୋଡ୍ ସମାନ ଅଛି"
    ),
    GH_SYNC_STATUS_AHEAD(
        "Changes in CodeForge IDE are ready to be pushed",
        "CodeForge IDE ର ପରିବର୍ତ୍ତନଗୁଡ଼ିକ GitHub କୁ ପୁସ୍ ହେବାକୁ ପ୍ରସ୍ତୁତ"
    ),
    GH_SYNC_STATUS_BEHIND(
        "Newer commits are available on GitHub",
        "GitHub ରେ ନୂଆ କମିଟ୍ ଅଛି — ପ୍ରଥମେ Pull କରନ୍ତୁ"
    ),
    GH_SYNC_STATUS_DIVERGED(
        "Both GitHub and CodeForge IDE have new changes. Pull latest before pushing (force-push is disabled).",
        "GitHub ଓ CodeForge IDE ଉଭୟରେ ନୂଆ ପରିବର୍ତ୍ତନ ଅଛି। ପୁସ୍ କରିବା ପୂର୍ବରୁ Pull କରନ୍ତୁ (Force-push ବନ୍ଦ ଅଛି)।"
    ),
    GH_SYNC_STATUS_DISCONNECTED(
        "Connect a GitHub repository to track changes, inspect visual diffs, and push atomically.",
        "ପରିବର୍ତ୍ତନ ଦେଖିବାକୁ ଓ ୧-କ୍ଲିକ୍‌ରେ ପୁସ୍ କରିବାକୁ ଏକ GitHub ରିପୋଜିଟୋରୀ ଯୋଡ଼ନ୍ତୁ।"
    ),
    GH_SYNC_COMMIT_MESSAGE("Commit message", "କମିଟ୍ ମେସେଜ୍"),
    GH_SYNC_COMMIT_PLACEHOLDER(
        "Describe your changes (optional — smart default used if blank)",
        "ଆପଣଙ୍କ ପରିବର୍ତ୍ତନ ବିଷୟରେ ଲେଖନ୍ତୁ (ଇଚ୍ଛାଧୀନ)"
    ),
    GH_SYNC_CHANGED_FILES("changed files", "ଟି ପରିବର୍ତ୍ତିତ ଫାଇଲ୍"),
    GH_SYNC_BADGE_MODIFIED("Modified", "ପରିବର୍ତ୍ତିତ"),
    GH_SYNC_BADGE_ADDED("Added", "ନୂଆ"),
    GH_SYNC_BADGE_DELETED("Deleted", "ବିଲୋପ"),
    GH_SYNC_BTN_CHECK("Check sync status", "ସିଙ୍କ୍ ସ୍ଥିତି ଯାଞ୍ଚ କରନ୍ତୁ"),
    GH_SYNC_BTN_PUSH("Push changes to GitHub", "GitHub କୁ ପରିବର୍ତ୍ତନ ପୁସ୍ କରନ୍ତୁ"),
    GH_SYNC_BTN_PULL("Pull latest from GitHub", "GitHub ରୁ ସଦ୍ୟତମ Pull କରନ୍ତୁ"),
    GH_SYNC_DISCONNECT_TITLE("Disconnect GitHub repository", "GitHub ରିପୋଜିଟୋରୀ ବିଚ୍ଛିନ୍ନ କରିବେ କି?"),
    GH_SYNC_DISCONNECT_CONFIRM("Disconnect", "ବିଚ୍ଛିନ୍ନ କରନ୍ତୁ"),
    GH_SYNC_OPEN_GITHUB("Open on GitHub", "GitHub ରେ ଖୋଲନ୍ତୁ"),
    GH_SYNC_DIFF_UNIFIED("Unified", "ଏକତ୍ର"),
    GH_SYNC_DIFF_SPLIT("Side-by-Side", "ପାଖାପାଖି"),
    GH_SYNC_DIFF_LAST_SYNCED("Last synced with GitHub", "GitHub ସହ ଶେଷ ସିଙ୍କ୍"),
    GH_SYNC_DIFF_CURRENT("Current changes", "ବର୍ତ୍ତମାନର ପରିବର୍ତ୍ତନ"),
    GH_SYNC_DIFF_BINARY(
        "Binary file — line-by-line text diff is unavailable.",
        "ଏହା ଏକ ବାଇନାରୀ ଫାଇଲ୍ — ଟେକ୍ସଟ୍ ଡିଫ୍ ଦେଖାଇହେବ ନାହିଁ।"
    ),
    GH_SYNC_LAST_SYNCED_NEVER("Not synced yet", "ଏପର୍ଯ୍ୟନ୍ତ ସିଙ୍କ୍ ହୋଇନାହିଁ"),
    GH_SYNC_CREATE_CONFIRM("Create & Connect", "ତିଆରି ଓ ଯୋଡ଼ନ୍ତୁ"),
    GH_SYNC_LOADING_DIFFERENCES("Loading file differences", "ଫାଇଲ୍ ପାର୍ଥକ୍ୟ ଲୋଡ୍ ହେଉଛି..."),
    GH_SYNC_PUSHING_HEADER("Pushing changes to GitHub", "GitHub କୁ ପରିବର୍ତ୍ତନ ପୁଶ୍ ହେଉଛି..."),
    GH_SYNC_STAGE_FETCHING_REMOTE("Fetching remote files", "ରିମୋଟ୍ ଫାଇଲ୍ ଅଣାଯାଉଛି"),
    GH_SYNC_STAGE_PREPARING_COMMIT("Preparing files for commit", "କମିଟ୍ ପାଇଁ ଫାଇଲ୍ ପ୍ରସ୍ତୁତ ହେଉଛି"),
    GH_SYNC_STAGE_UPLOADING("Uploading changes", "ପରିବର୍ତ୍ତନ ଅପଲୋଡ୍ ହେଉଛି"),
    GH_SYNC_STAGE_PUSHED_MERGED("Successfully pushed & merged", "ସଫଳତାର ସହ ପୁଶ୍ ଓ ମର୍ଜ ହେଲା"),

    // ── Stage 19 Performance Diagnostic & Compose Stability Auditor ──
    PERF_AUDIT_TITLE("Performance Audit", "ପର୍ଫରମାନ୍ସ ଅଡିଟ୍"),
    PERF_TAB_OFFLINE("Offline Inspector", "ଅଫଲାଇନ୍ ଇନସ୍ପେକ୍ଟର୍"),
    PERF_TAB_METRICS("Real Metrics & Benchmarks", "ରିଅଲ୍ ମେଟ୍ରିକ୍ସ ଓ ବେଞ୍ଚମାର୍କ"),
    PERF_KPI_P0("P0 Critical", "P0 ଗୁରୁତର"),
    PERF_KPI_P1("P1 High", "P1 ଉଚ୍ଚ"),
    PERF_KPI_P2("P2 Medium", "P2 ମଧ୍ୟମ"),
    PERF_KPI_STABILITY("Stability", "ସ୍ଥିରତା"),
    PERF_FILTER_ALL("All", "ସବୁ"),
    PERF_JUMP_TO_LINE("Jump to Line", "ଲାଇନ୍‌କୁ ଯାଆନ୍ତୁ"),
    PERF_RESCAN_OFFLINE("Re-Scan Offline", "ପୁଣି ସ୍କାନ୍ କରନ୍ତୁ"),
    PERF_COPY_FOR_GEMINI("Copy for Gemini", "Gemini ପାଇଁ କପି"),
    PERF_SCANNING("Scanning Kotlin sources...", "Kotlin ଫାଇଲ୍ ସ୍କାନ୍ ହେଉଛି..."),
    PERF_EMPTY_CLEAN(
        "No P0/P1/P2 bottlenecks detected for this filter.",
        "ଏହି ଫିଲ୍ଟର୍‌ରେ କୌଣସି P0/P1/P2 ସମସ୍ୟା ମିଳିଲା ନାହିଁ।"
    ),
    PERF_SCAN_WORKSPACE_METRICS("Scan Workspace Metrics", "ୱାର୍କସ୍ପେସ୍ ମେଟ୍ରିକ୍ସ ଖୋଜନ୍ତୁ"),
    PERF_IMPORT_METRICS_LOG("Import Metrics / Log", "ମେଟ୍ରିକ୍ସ / ଲଗ୍ ଇମ୍ପୋର୍ଟ"),
    PERF_GEN_CLOUD_WORKFLOW("Generate Cloud Perf Workflow", "କ୍ଲାଉଡ୍ Perf ୱାର୍କଫ୍ଲୋ ତିଆରି"),
    PERF_HONEST_TIMING_TITLE("Why Real Timings Need Compilation", "ଅସଲି ମିଲିସେକେଣ୍ଡ ସମୟ ପାଇଁ କମ୍ପାଇଲ୍ ଦରକାର"),
    PERF_HONEST_TIMING_BODY(
        "True Compose compiler stability reports and millisecond benchmarks require Kotlin/Gradle compilation. Generate the non-destructive Cloud Perf Workflow, run on-device Gradle with -PcomposeCompilerReports=true, or import existing *-classes.txt / *-composables.txt / PERF_BENCH logs below.",
        "ଅସଲି Compose କମ୍ପାଇଲର୍ ରିପୋର୍ଟ ଓ ମିଲିସେକେଣ୍ଡ ବେଞ୍ଚମାର୍କ ପାଇଁ Kotlin/Gradle କମ୍ପାଇଲ୍ ଆବଶ୍ୟକ। ଆପଣ କ୍ଲାଉଡ୍ Perf ୱାର୍କଫ୍ଲୋ ତିଆରି କରିପାରିବେ କିମ୍ବା *-classes.txt / *-composables.txt / PERF_BENCH ଲଗ୍ ଇମ୍ପୋର୍ଟ କରିପାରିବେ।"
    ),
    PERF_COMPILER_METRICS_TITLE("Compose Compiler Stability Metrics", "Compose କମ୍ପାଇଲର୍ ସ୍ଥିରତା ମେଟ୍ରିକ୍ସ"),
    PERF_BENCHMARK_TABLE_TITLE("Measured Benchmark Table", "ମାପାଯାଇଥିବା ବେଞ୍ଚମାର୍କ ତାଲିକା"),
    PERF_NON_DESTRUCTIVE_NOTE(
        "Non-destructive: Auditing never modifies or leaves temp files in src/main/.",
        "ସୁରକ୍ଷିତ: ଅଡିଟ୍ କେବେ ବି src/main/ ର ମୂଳ କୋଡ୍ ବଦଳାଏ ନାହିଁ।"
    ),

    // ── Stage 20 Next-Gen Smart Patcher Pro ──
    AI_PATCHER_STRICT_DRY_RUN("Strict Dry-Run", "କଠୋର ଡ୍ରାଏ-ରନ୍"),
    AI_PATCHER_CONFIRM_MATCH("Confirm Match", "ମ୍ୟାଚ୍ ନିଶ୍ଚିତ କରନ୍ତୁ"),
    AI_PATCHER_COPY_FIX_PROMPT("Copy AI Fix Prompt", "AI ଫିକ୍ସ ପ୍ରମ୍ପ୍ଟ କପି"),
    AI_PATCHER_EXPAND_CONTEXT("Expand Context (+3 lines)", "୩ ଲାଇନ୍ କଣ୍ଟେକ୍ସଟ୍ ଯୋଡ଼ନ୍ତୁ"),
    AI_PATCHER_NEW_FILE_BADGE("New File", "ନୂଆ ଫାଇଲ୍"),
    AI_PATCHER_OVERWRITE_WARNING("Target file already exists — will overwrite", "ପୁରୁଣା ଫାଇଲ୍ ଆଗରୁ ଅଛି — ଓଭରରାଇଟ୍ ହେବ"),
    AI_PATCHER_DRIFT_MISSING("Missing in FIND", "FIND ରେ ନାହିଁ"),
    AI_PATCHER_DRIFT_EXTRA("Extra in FIND", "FIND ରେ ଅଧିକ ଅଛି"),

    // ── Stage 21 Pro Auto-Save, Session Persistence & DocumentsProvider ──
    AUTOSAVE_BADGE_SAVED("Saved", "ସେଭ୍ ହେଲା"),
    SETTINGS_AUTOSAVE_DELAY_LABEL("Auto-Save Delay", "ଅଟୋସେଭ୍ ବିଳମ୍ବ ସମୟ"),
    SETTINGS_AUTOSAVE_APP_SWITCH_SUB(
        "Also auto-saves all open tabs on tab switch or app switch",
        "ଟ୍ୟାବ୍ ବଦଳାଇଲେ ବା ଆପ୍ ମିନିମାଇଜ୍ କଲେ ବି ସବୁ ଟ୍ୟାବ୍ ଆପେ ସେଭ୍ ହେବ"
    ),
    SETTINGS_RESTORE_SESSION_TITLE(
        "Restore Last Session on Startup",
        "ଆପ୍ ଖୋଲିଲେ ଶେଷ ସେସନ୍ ଫେରାଇ ଆଣନ୍ତୁ"
    ),
    SETTINGS_RESTORE_SESSION_SUB(
        "Reopen last project, open tabs, cursor, and unsaved drafts",
        "ଶେଷ ପ୍ରୋଜେକ୍ଟ, ଖୋଲା ଟ୍ୟାବ୍, କର୍ସର୍ ଓ ଅସେଭ୍ ଡ୍ରାଫ୍ଟ ଆପେ ଖୋଲିବ"
    ),
    SETTINGS_SYSTEM_FILES_TITLE(
        "Phone Folder Sync (SAF)",
        "ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF)"
    ),
    SETTINGS_SYSTEM_FILES_SUB(
        "Link Documents/CodeForge via SAF for ZArchiver, MT Manager, Files, and PC USB access",
        "ZArchiver, MT Manager, Files ଓ PC USB ପାଇଁ Documents/CodeForge ଲିଙ୍କ୍ କରନ୍ତୁ"
    ),

    // ── Stage 21.3 Play-Protect-Clean SAF Linked Folder Sync ──
    MENU_PHONE_FOLDER_SYNC(
        "Phone Folder Sync (SAF)",
        "ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF)"
    ),
    SAF_SYNC_BADGE_LINKED(
        "Linked • Auto-Mirror",
        "ଲିଙ୍କ୍ ଅଛି • ଅଟୋ-ମିରର୍"
    ),
    SAF_DIALOG_TITLE(
        "Phone Folder Sync (SAF)",
        "ଫୋନ୍ ଫୋଲ୍ଡର୍ ସିଙ୍କ୍ (SAF)"
    ),
    SAF_DIALOG_EXPLANATION(
        "Pick a folder such as Documents/CodeForge so Android Files, ZArchiver, MT Manager, or PC USB can open and edit your project directly. Tokens and keystores stay private.",
        "Documents/CodeForge ଭଳି ଏକ ଫୋଲ୍ଡର୍ ବାଛନ୍ତୁ, ଯାହାଦ୍ୱାରା Android Files, ZArchiver, MT Manager ବା PC USB ରୁ ସିଧା ପ୍ରୋଜେକ୍ଟ ଫାଇଲ୍ ଖୋଲି ଏଡିଟ୍ କରିହେବ। ଟୋକେନ୍ ଓ Keystore ସମ୍ପୂର୍ଣ୍ଣ ସୁରକ୍ଷିତ ରହିବ।"
    ),
    SAF_STATUS_LINKED(
        "Linked",
        "ଲିଙ୍କ୍ ଅଛି"
    ),
    SAF_STATUS_NOT_LINKED(
        "Not linked yet",
        "ଏପର୍ଯ୍ୟନ୍ତ ଲିଙ୍କ୍ ହୋଇନାହିଁ"
    ),
    SAF_AUTO_MIRROR_TITLE(
        "Auto-Mirror on Save",
        "ସେଭ୍ କଲେ ଅଟୋ-ମିରର୍"
    ),
    SAF_AUTO_MIRROR_SUB(
        "Mirror saved edits, AI patches, and new files automatically to your linked folder",
        "ସେଭ୍, AI ପ୍ୟାଚ୍ ଓ ନୂଆ ଫାଇଲ୍ ଆପେ ଲିଙ୍କ୍ ଫୋଲ୍ଡର୍‌ରେ ସେଭ୍ ହେବ"
    ),
    SAF_LINK_FOLDER_BTN(
        "Link Phone Folder",
        "ଫୋନ୍ ଫୋଲ୍ଡର୍ ଲିଙ୍କ୍ କରନ୍ତୁ"
    ),
    SAF_CHANGE_FOLDER_BTN(
        "Change Folder",
        "ଫୋଲ୍ଡର୍ ବଦଳାନ୍ତୁ"
    ),
    SAF_SYNC_NOW_BTN(
        "Sync Now (Push & Pull)",
        "ଏବେ ସିଙ୍କ୍ କରନ୍ତୁ (Push & Pull)"
    ),
    SAF_SYNCING_LABEL(
        "Syncing with phone folder…",
        "ଫୋନ୍ ଫୋଲ୍ଡର୍ ସହ ସିଙ୍କ୍ ହେଉଛି…"
    ),
    SAF_UNLINK_BTN(
        "Unlink Folder",
        "ଲିଙ୍କ୍ ହଟାନ୍ତୁ"
    ),
    SAF_UNLINK_HINT(
        "Unlinking stops sync only — files inside Documents/CodeForge are never deleted.",
        "ଲିଙ୍କ୍ ହଟାଇଲେ କେବଳ ସିଙ୍କ୍ ବନ୍ଦ ହେବ — Documents/CodeForge ର ଫାଇଲ୍ ଡିଲିଟ୍ ହେବ ନାହିଁ।"
    ),

    // ── Stage 21.4 Home Page Multi-Project Hub & External Open with ──
    HOME_MY_PROJECTS(
        "My Projects",
        "ମୋ ପ୍ରୋଜେକ୍ଟଗୁଡ଼ିକ"
    ),
    HOME_NEW_PROJECT_SHORT(
        "New",
        "ନୂଆ"
    ),
    HOME_IMPORT_ZIP_SHORT(
        "Import ZIP",
        "ZIP ଆଣନ୍ତୁ"
    ),
    HOME_OPEN_FOLDER_SHORT(
        "Open Folder",
        "ଫୋଲ୍ଡର୍ ଖୋଲନ୍ତୁ"
    ),
    HOME_SEARCH_PROJECTS_HINT(
        "Search projects…",
        "ପ୍ରୋଜେକ୍ଟ ଖୋଜନ୍ତୁ…"
    ),
    HOME_NO_PROJECTS_YET(
        "No projects yet. Tap + New or Import ZIP to start.",
        "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି ପ୍ରୋଜେକ୍ଟ ନାହିଁ। + ନୂଆ କିମ୍ବା ZIP ଆଣନ୍ତୁ ଟ୍ୟାପ୍ କରନ୍ତୁ।"
    ),
    HOME_NO_PROJECTS_MATCH(
        "No projects match your search.",
        "ଆପଣଙ୍କ ସର୍ଚ୍ଚ ସହ କୌଣସି ପ୍ରୋଜେକ୍ଟ ମିଳୁନାହିଁ।"
    ),
    PROJECT_ACTION_OPEN(
        "Open Project",
        "ପ୍ରୋଜେକ୍ଟ ଖୋଲନ୍ତୁ"
    ),
    PROJECT_ACTION_PIN(
        "Pin",
        "ପିନ୍ କରନ୍ତୁ"
    ),
    PROJECT_ACTION_UNPIN(
        "Unpin",
        "ଅନ୍‌ପିନ୍ କରନ୍ତୁ"
    ),
    PROJECT_ACTION_RENAME(
        "Rename Project",
        "ପ୍ରୋଜେକ୍ଟ ନାମ ବଦଳାନ୍ତୁ"
    ),
    PROJECT_ACTION_EXPORT_ZIP(
        "Export ZIP",
        "ZIP ଏକ୍ସପୋର୍ଟ"
    ),
    PROJECT_ACTION_DELETE(
        "Delete Project",
        "ପ୍ରୋଜେକ୍ଟ ଡିଲିଟ୍ କରନ୍ତୁ"
    ),
    PROJECT_RENAME_LABEL(
        "Project Name",
        "ପ୍ରୋଜେକ୍ଟ ନାମ"
    ),
    PROJECT_RENAME_INVALID(
        "Enter a valid name (no slashes, max 64 chars).",
        "ସଠିକ୍ ନାମ ଦିଅନ୍ତୁ (slash ବିନା, ସର୍ବାଧିକ 64 ଅକ୍ଷର)।"
    ),
    PROJECT_DELETE_CONFIRM_BODY(
        "Local workspace files will be permanently removed. Files mirrored inside Documents/CodeForge (SAF) will stay untouched.",
        "ଲୋକାଲ୍ ୱାର୍କସ୍ପେସ୍ ଫାଇଲ୍ ସ୍ଥାୟୀ ଭାବରେ ଡିଲିଟ୍ ହେବ। Documents/CodeForge (SAF) ରେ ଥିବା ଫାଇଲ୍ ସୁରକ୍ଷିତ ରହିବ।"
    ),
    PROJECT_BADGE_GITHUB(
        "GitHub",
        "GitHub ସିଙ୍କ୍"
    ),
    PROJECT_BADGE_SAF(
        "SAF",
        "SAF ଫୋଲ୍ଡର୍"
    ),
    OPEN_WITH_UNSUPPORTED(
        "This file type is not supported for code editing or ZIP import.",
        "ଏହି ଫାଇଲ୍ ପ୍ରକାର କୋଡ୍ ଏଡିଟ୍ କିମ୍ବା ZIP ଇମ୍ପୋର୍ଟ ପାଇଁ ସମର୍ଥିତ ନୁହେଁ।"
    ),
    OPEN_WITH_TOO_LARGE(
        "File is larger than 5 MB limit for Quick Open.",
        "Quick Open ପାଇଁ ଫାଇଲ୍ ସୀମା 5 MB ରୁ ଅଧିକ।"
    ),
    OPEN_WITH_IMPORTING_ZIP(
        "Importing ZIP project from external app…",
        "ବାହାର ଆପ୍‌ରୁ ZIP ପ୍ରୋଜେକ୍ଟ ଇମ୍ପୋର୍ଟ ହେଉଛି…"
    ),

    // ── Stage 22: 1-Tap GitHub CI Presets & Play Store Auto-Sign Suite ──
    CI_PRESETS_CARD_TITLE(
        "CI & Play Store Auto-Build",
        "CI ଓ Play Store ଅଟୋ-ବିଲ୍ଡ"
    ),
    CI_PRESETS_CARD_SUB(
        "Add GitHub Actions workflows in 1 tap or configure encrypted Play Store signing secrets.",
        "୧ ଟ୍ୟାପ୍‌ରେ GitHub Actions ୱାର୍କଫ୍ଲୋ ଯୋଡ଼ନ୍ତୁ ବା ଏନ୍‌କ୍ରିପ୍ଟେଡ୍ Play Store ସାଇନିଂ ସେଟ୍ କରନ୍ତୁ।"
    ),
    CI_BTN_AUTO_APK(
        "Auto APK (build-apk.yml)",
        "ଅଟୋ APK (build-apk.yml)"
    ),
    CI_BTN_PLAYSTORE_AAB(
        "Play Store AAB",
        "Play Store AAB ଫାଇଲ୍"
    ),
    CI_BTN_AUTO_UPLOAD_TOGGLE(
        "Auto-Upload to Play Console Internal Track",
        "Play Console Internal Track କୁ ଅଟୋ-ଅପ୍‌ଲୋଡ୍"
    ),
    CI_BTN_AUTO_SIGN(
        "Play Store Auto-Sign",
        "Play Store ଅଟୋ-ସାଇନ୍"
    ),
    CI_PRESET_CONFIGURED(
        "Configured",
        "ସେଟ୍ ଅଛି"
    ),
    CI_OVERWRITE_TITLE(
        "Update Workflow File?",
        "ୱାର୍କଫ୍ଲୋ ଫାଇଲ୍ ଅପ୍‌ଡେଟ୍ କରିବେ କି?"
    ),
    CI_OVERWRITE_BODY(
        "This workflow file already exists. Replace it with the latest project-aware template?",
        "ଏହି ୱାର୍କଫ୍ଲୋ ଫାଇଲ୍ ଆଗରୁ ଅଛି। ନୂଆ ପ୍ରୋଜେକ୍ଟ-ଆଧାରିତ ଟେମ୍ପଲେଟ୍ ସହ ଅପ୍‌ଡେଟ୍ କରିବେ କି?"
    ),
    CI_OVERWRITE_CONFIRM(
        "Update",
        "ଅପ୍‌ଡେଟ୍ କରନ୍ତୁ"
    ),
    AUTOSIGN_TITLE(
        "Play Store Auto-Sign Setup",
        "Play Store ଅଟୋ-ସାଇନ୍ ସେଟଅପ୍"
    ),
    AUTOSIGN_SECURITY_NOTE(
        "Keystores stay strictly in private app storage (never committed to Git). Secrets are sealed with Curve25519 before uploading.",
        "Keystore କେବଳ ଆପ୍‌ର ପ୍ରାଇଭେଟ୍ ଷ୍ଟୋରେଜ୍‌ରେ ରହିବ (Git କୁ କଦାପି ଯିବ ନାହିଁ)। ସିକ୍ରେଟ୍ Curve25519 ରେ ଏନ୍‌କ୍ରିପ୍ଟ ହୋଇ ଅପ୍‌ଲୋଡ୍ ହୁଏ।"
    ),
    AUTOSIGN_TAB_GENERATE(
        "Generate New",
        "ନୂଆ ତିଆରି କରନ୍ତୁ"
    ),
    AUTOSIGN_TAB_IMPORT(
        "Import Existing",
        "ପୁରୁଣା ଆଣନ୍ତୁ"
    ),
    AUTOSIGN_ALIAS_LABEL(
        "Key Alias",
        "କି ଆଲିଆସ୍ (Alias)"
    ),
    AUTOSIGN_STORE_PASS_LABEL(
        "Store Password",
        "ଷ୍ଟୋର୍ ପାସୱାର୍ଡ"
    ),
    AUTOSIGN_KEY_PASS_LABEL(
        "Key Password",
        "କି ପାସୱାର୍ଡ"
    ),
    AUTOSIGN_CN_LABEL(
        "Developer / App Name (CN)",
        "ଡେଭେଲପର୍ / ଆପ୍ ନାମ (CN)"
    ),
    AUTOSIGN_GENERATE_PASS_BTN(
        "Strong Password",
        "ଶକ୍ତିଶାଳୀ ପାସୱାର୍ଡ"
    ),
    AUTOSIGN_GENERATE_KEY_BTN(
        "Generate 2048-bit RSA Keystore",
        "2048-bit RSA Keystore ତିଆରି କରନ୍ତୁ"
    ),
    AUTOSIGN_IMPORT_KEY_BTN(
        "Pick .jks / .keystore / .p12 File",
        ".jks / .keystore / .p12 ଫାଇଲ୍ ବାଛନ୍ତୁ"
    ),
    AUTOSIGN_SERVICE_ACCOUNT_LABEL(
        "Play Service Account JSON (Optional)",
        "Play Service Account JSON (ଇଚ୍ଛାଧୀନ)"
    ),
    AUTOSIGN_PICK_JSON_BTN(
        "Pick JSON File",
        "JSON ଫାଇଲ୍ ବାଛନ୍ତୁ"
    ),
    AUTOSIGN_BACKUP_BTN(
        "Save Keystore Backup",
        "Keystore ବ୍ୟାକଅପ୍ ସେଭ୍ କରନ୍ତୁ"
    ),
    AUTOSIGN_UPLOAD_SECRETS_BTN(
        "Upload Secrets to GitHub Actions",
        "GitHub Actions କୁ ସିକ୍ରେଟ୍ ଅପ୍‌ଲୋଡ୍ କରନ୍ତୁ"
    ),
    AUTOSIGN_UPLOADING(
        "Encrypting & uploading secrets…",
        "ଏନ୍‌କ୍ରିପ୍ଟ ଓ ଅପ୍‌ଲୋଡ୍ ହେଉଛି…"
    ),
    AUTOSIGN_OPEN_SECRETS_PAGE(
        "Open GitHub Secrets Page",
        "GitHub Secrets ପେଜ୍ ଖୋଲନ୍ତୁ"
    ),
    AUTOSIGN_KEYSTORE_READY(
        "Keystore ready in private vault",
        "Keystore ପ୍ରାଇଭେଟ୍ ଭଲ୍ଟରେ ପ୍ରସ୍ତୁତ ଅଛି"
    ),
    AUTOSIGN_UPLOAD_SUCCESS(
        "All secrets encrypted & uploaded to GitHub Actions.",
        "ସବୁ ସିକ୍ରେଟ୍ ଏନ୍‌କ୍ରିପ୍ଟ ହୋଇ GitHub Actions ରେ ଅପ୍‌ଲୋଡ୍ ହେଲା।"
    ),

    // ── Stage 23: Offline Toolchain Upgrade & APK/AAB Builds Vault ──
    MENU_OFFLINE_BUILDS_VAULT(
        "Offline Builds Vault",
        "ଅଫଲାଇନ୍ ବିଲ୍ଡ୍ ଭଲ୍ଟ"
    ),
    VAULT_TITLE(
        "Offline Builds Vault",
        "ଅଫଲାଇନ୍ ବିଲ୍ଡ୍ ଭଲ୍ଟ"
    ),
    VAULT_SUBTITLE(
        "Saved APKs & AABs ready to install, export, or share offline",
        "ଅଫଲାଇନ୍‌ରେ ଇନ୍‌ଷ୍ଟଲ୍, ସେଭ୍ ବା ସେୟାର୍ ପାଇଁ ରଖାଯାଇଥିବା APK/AAB"
    ),
    VAULT_SUMMARY_COUNT(
        "Saved Builds",
        "ସେଭ୍ ଥିବା ବିଲ୍ଡ୍"
    ),
    VAULT_SUMMARY_STORAGE(
        "Storage Used",
        "ବ୍ୟବହୃତ ଷ୍ଟୋରେଜ୍"
    ),
    VAULT_DOWNLOAD_LATEST_APK(
        "Download Latest APK from GitHub",
        "GitHub ରୁ ନୂଆ APK ଡାଉନଲୋଡ୍ କରନ୍ତୁ"
    ),
    VAULT_DOWNLOADING(
        "Downloading release APK...",
        "ରିଲିଜ୍ APK ଡାଉନଲୋଡ୍ ହେଉଛି..."
    ),
    VAULT_EMPTY_TITLE(
        "No offline builds saved yet",
        "ଏପର୍ଯ୍ୟନ୍ତ କୌଣସି ଅଫଲାଇନ୍ ବିଲ୍ଡ୍ ନାହିଁ"
    ),
    VAULT_EMPTY_SUB(
        "Build locally, run Direct Offline Build, or download the latest APK from GitHub Releases.",
        "ଲୋକାଲ୍ ବିଲ୍ଡ୍ କରନ୍ତୁ ବା GitHub Releases ରୁ ନୂଆ APK ଏଠାକୁ ଡାଉନଲୋଡ୍ କରନ୍ତୁ।"
    ),
    VAULT_BTN_INSTALL(
        "Install",
        "ଇନ୍‌ଷ୍ଟଲ୍"
    ),
    VAULT_BTN_SAVE_TO_PHONE(
        "Save to Phone",
        "ଫୋନ୍‌ରେ ସେଭ୍"
    ),
    VAULT_BTN_SHARE(
        "Share",
        "ସେୟାର୍"
    ),
    VAULT_BTN_DELETE(
        "Delete",
        "ହଟାନ୍ତୁ"
    ),
    VAULT_DELETE_TITLE(
        "Delete Saved Build?",
        "ସେଭ୍ ଥିବା ବିଲ୍ଡ୍ ହଟାଇବେ କି?"
    ),
    VAULT_DELETE_BODY(
        "This permanently removes the archived APK/AAB from the Offline Vault.",
        "ଏହି APK/AAB ଫାଇଲ୍ ଅଫଲାଇନ୍ ଭଲ୍ଟରୁ ସମ୍ପୂର୍ଣ୍ଣ ହଟିଯିବ।"
    ),
    VAULT_BADGE_16KB_OK(
        "16 KB OK",
        "16 KB ଠିକ୍"
    ),
    VAULT_BADGE_16KB_WARN(
        "Align Warn",
        "ଆଲାଇନ୍ ସତର୍କତା"
    ),
    TOOLCHAIN_JDK21_LABEL(
        "OpenJDK 21 ARM64",
        "OpenJDK 21 ARM64 ରନ୍‌ଟାଇମ୍"
    ),
    PREFLIGHT_TITLE(
        "Device Pre-Flight Check",
        "ଡିଭାଇସ୍ ପ୍ରି-ଫ୍ଲାଇଟ୍ ଯାଞ୍ଚ"
    ),
    PREFLIGHT_READY(
        "Ready for offline Gradle",
        "ଅଫଲାଇନ୍ Gradle ପାଇଁ ପ୍ରସ୍ତୁତ"
    ),
    PREFLIGHT_CLOUD_RECOMMENDED(
        "Use GitHub Cloud Build",
        "GitHub Cloud Build ବ୍ୟବହାର କରନ୍ତୁ"
    ),
    // Stage 24: Play Store 5-Point AAB Compliance Checker & Bilingual Publishing Guide
    PLAY_GUIDE_TITLE(
        "Play Store Guide & Check",
        "Play Store ଗାଇଡ୍ ଓ ଯାଞ୍ଚ"
    ),
    PLAY_GUIDE_SUBTITLE(
        "5-Point AAB Compliance & Publishing Guide",
        "୫-ପଏଣ୍ଟ AAB ଯାଞ୍ଚ ଓ ପବ୍ଲିସିଂ ଗାଇଡ୍"
    ),
    PLAY_GUIDE_TOOLS_TITLE(
        "Play Store Publishing Guide & 5-Point Check",
        "Play Store ପବ୍ଲିସିଂ ଗାଇଡ୍ ଓ ୫-ପଏଣ୍ଟ ଯାଞ୍ଚ"
    ),
    PLAY_GUIDE_TOOLS_SUB(
        "Check .aab rules, APK vs AAB, 6 steps & troubleshooting",
        ".aab ନିୟମ, APK ବନାମ AAB, ୬ଟି ଷ୍ଟେପ୍ ଓ ସମସ୍ୟା ସମାଧାନ"
    ),
    PLAY_GUIDE_BTN_STEP_BY_STEP(
        "Step-by-Step Guide",
        "ସହଜ ଗାଇଡ୍ ଦେଖନ୍ତୁ"
    ),
    PLAY_GUIDE_BTN_CHECK_AAB(
        "Check AAB",
        "AAB ଯାଞ୍ଚ"
    ),
    PLAY_GUIDE_BTN_CHECK_APK(
        "Check APK",
        "APK ଯାଞ୍ଚ"
    ),
    PLAY_GUIDE_BTN_GUIDE(
        "Play Guide",
        "Play ଗାଇଡ୍"
    ),
    PLAY_GUIDE_BTN_RECHECK(
        "Re-check Now",
        "ପୁଣି ଯାଞ୍ଚ କରନ୍ତୁ"
    ),
    PLAY_GUIDE_SEC_COMPLIANCE(
        "Live 5-Point Compliance Summary",
        "ଲାଇଭ୍ ୫-ପଏଣ୍ଟ କମ୍ପ୍ଲାଏନ୍ସ ଯାଞ୍ଚ"
    ),
    PLAY_GUIDE_SEC_COMPARE(
        "APK vs AAB Comparison",
        "APK ବନାମ AAB ତୁଳନା"
    ),
    PLAY_GUIDE_SEC_FLOW(
        "2-Track Cloud Build Flow",
        "୨-ଟ୍ରାକ୍ କ୍ଲାଉଡ୍ ବିଲ୍ଡ୍ ଫ୍ଲୋ"
    ),
    PLAY_GUIDE_SEC_STEPS(
        "6-Step Beginner Guide",
        "୬-ଷ୍ଟେପ୍ ଆରମ୍ଭରୁ Play Store ଗାଇଡ୍"
    ),
    PLAY_GUIDE_SEC_CHECKLIST(
        "Pre-Publish Checklist",
        "ପବ୍ଲିସ୍ ପୂର୍ବରୁ ଚେକ୍‌ଲିଷ୍ଟ୍"
    ),
    PLAY_GUIDE_SEC_RULES(
        "3 Golden Rules",
        "୩ଟି ସୁନା ନିୟମ"
    ),
    PLAY_GUIDE_SEC_TROUBLESHOOT(
        "Troubleshooting Guide",
        "ସାଧାରଣ ତ୍ରୁଟି ଓ ସମାଧାନ"
    ),
    PLAY_GUIDE_STATUS_PASS(
        "PASS",
        "ଠିକ୍"
    ),
    PLAY_GUIDE_STATUS_WARN(
        "WARN",
        "ସତର୍କତା"
    ),
    PLAY_GUIDE_STATUS_FAIL(
        "FAIL",
        "ତ୍ରୁଟି"
    ),
    // Stage 25: 7 Built-In Default Pro Plugins & Vibrant Multi-Color Vector Icons
    PRO_PLUGINS_SECTION_TITLE(
        "Built-In Pro Plugins (9 Pre-Installed)",
        "ବିଲ୍ଟ୍-ଇନ୍ ପ୍ରୋ ପ୍ଲଗିନ୍ (୯ଟି ପ୍ରି-ଇନ୍‌ଷ୍ଟଲ୍)"
    ),
    PRO_PLUGINS_BADGE(
        "Built-In",
        "ବିଲ୍ଟ୍-ଇନ୍"
    ),
    PRO_FORMATTER_TITLE(
        "Format Code",
        "କୋଡ୍ ଫର୍ମାଟ୍ କରନ୍ତୁ"
    ),
    PRO_FORMATTER_SUB(
        "Prettier-style offline formatter (JSON, XML, Kotlin, C++, Python)",
        "ଅଫଲାଇନ୍‌ରେ JSON, XML, Kotlin, C++ ଓ Python ସଜାନ୍ତୁ"
    ),
    PRO_SNIPPETS_TITLE(
        "Snippets Pro",
        "ସ୍ନିପେଟ୍ସ ପ୍ରୋ"
    ),
    PRO_SNIPPETS_SUB(
        "1-tap offline templates for Compose, C++17, Python, Web & Gradle",
        "Compose, C++17, Python, Web ଓ Gradle ପାଇଁ ୧-ଟ୍ୟାପ୍ କୋଡ୍"
    ),
    PRO_SNIPPETS_SEARCH(
        "Search snippets...",
        "ସ୍ନିପେଟ୍ ଖୋଜନ୍ତୁ..."
    ),
    PRO_SNIPPETS_INSERT(
        "Insert",
        "ଯୋଡ଼ନ୍ତୁ"
    ),
    PRO_CODEMAP_TITLE(
        "CodeMap Outline",
        "କୋଡ୍‌ମ୍ୟାପ୍ ଆଉଟ୍‌ଲାଇନ୍"
    ),
    PRO_CODEMAP_SEARCH(
        "Filter classes, functions, IDs...",
        "କ୍ଲାସ୍, ଫଙ୍କ୍‌ସନ୍ ବା ID ଖୋଜନ୍ତୁ..."
    ),
    PRO_CODEMAP_EMPTY(
        "No symbols found in this file",
        "ଏହି ଫାଇଲ୍‌ରେ କୌଣସି ସିମ୍ବଲ୍ ମିଳିଲା ନାହିଁ"
    ),
    PRO_LOCALHOST_TITLE(
        "Built-In Localhost Server",
        "ବିଲ୍ଟ୍-ଇନ୍ Localhost ସର୍ଭର୍"
    ),
    PRO_LOCALHOST_SUB(
        "Serve workspace HTML/CSS/JS safely on 127.0.0.1",
        "ୱାର୍କସ୍ପେସ୍ HTML/CSS/JS କୁ 127.0.0.1 ରେ ଚଲାନ୍ତୁ"
    ),
    PRO_LOCALHOST_RUNNING(
        "Running on Loopback Only",
        "କେବଳ ଏହି ଫୋନ୍‌ରେ ଚାଲୁଛି"
    ),
    PRO_LOCALHOST_STOPPED(
        "Server Stopped",
        "ସର୍ଭର୍ ବନ୍ଦ ଅଛି"
    ),
    PRO_LOCALHOST_SECURITY_NOTE(
        "Bound strictly to 127.0.0.1 (private to this device). Stops automatically on exit.",
        "କେବଳ 127.0.0.1 ରେ ଚାଲେ (ଅନ୍ୟ ଡିଭାଇସ୍‌କୁ ଖୋଲା ନୁହେଁ)। ବନ୍ଦ କଲେ ଆପେ ଷ୍ଟପ୍ ହୁଏ।"
    ),
    PRO_LOCALHOST_START(
        "Start Server",
        "ସର୍ଭର୍ ଚାଲୁ କରନ୍ତୁ"
    ),
    PRO_LOCALHOST_STOP(
        "Stop Server",
        "ସର୍ଭର୍ ବନ୍ଦ କରନ୍ତୁ"
    ),
    PRO_LOCALHOST_COPY_URL(
        "Copy URL",
        "URL କପି"
    ),
    PRO_LOCALHOST_OPEN_BROWSER(
        "Open in Browser",
        "ବ୍ରାଉଜର୍‌ରେ ଖୋଲନ୍ତୁ"
    ),
    // Stage 26: Tools Hub Pro, Python Pyodide Runner & GitHub Manager Pro
    TOOLS_FILTER_ALL(
        "All",
        "ସବୁ"
    ),
    TOOLS_PINNED_RECENT_TITLE(
        "Pinned & Recent",
        "ପିନ୍ ଓ ନିକଟବର୍ତ୍ତୀ"
    ),
    TOOLS_PIN_ACTION(
        "Pin tool",
        "ଟୁଲ୍ ପିନ୍ କରନ୍ତୁ"
    ),
    TOOLS_UNPIN_ACTION(
        "Unpin tool",
        "ଅନ୍‌ପିନ୍ କରନ୍ତୁ"
    ),
    PRO_PYTHON_TITLE(
        "Python Runner (Pyodide)",
        "Python ରନର୍ (Pyodide)"
    ),
    PRO_PYTHON_SUB(
        "Run .py scripts, REPL, input() & matplotlib inline (on-demand HTTPS)",
        ".py ସ୍କ୍ରିପ୍ଟ, REPL, input() ଓ matplotlib ଗ୍ରାଫ୍ ଚଲାନ୍ତୁ"
    ),
    PRO_PYTHON_RUN_BTN(
        "Run",
        "ଚଲାନ୍ତୁ"
    ),
    PRO_PYTHON_STOP_BTN(
        "Stop",
        "ବନ୍ଦ କରନ୍ତୁ"
    ),
    PRO_PYTHON_CLEAR_BTN(
        "Clear",
        "ସଫା କରନ୍ତୁ"
    ),
    PRO_PYTHON_WRAP_BTN(
        "Wrap",
        "ଲାଇନ୍ ର‍୍ୟାପ୍"
    ),
    PRO_PYTHON_COPY_BTN(
        "Copy",
        "କପି"
    ),
    PRO_PYTHON_PILL_LABEL(
        "Run Python",
        "Python ଚଲାନ୍ତୁ"
    ),
    PRO_PYTHON_NO_FILE_HINT(
        "Quick Python scratchpad (no .py tab open)",
        "କ୍ୱିକ୍ Python ସ୍କ୍ରାଚ୍‌ପ୍ୟାଡ୍ (କୌଣସି .py ଫାଇଲ୍ ଖୋଲା ନାହିଁ)"
    ),
    PRO_GHMGR_TITLE(
        "GitHub Manager Pro",
        "GitHub ମ୍ୟାନେଜର୍ ପ୍ରୋ"
    ),
    PRO_GHMGR_SUB(
        "Branch CRUD, 1-tap quick commit, pinned repos, Gists & conflict resolver",
        "ବ୍ରାଞ୍ଚ CRUD, କ୍ୱିକ୍ କମିଟ୍, ପିନ୍ ରିପୋ, Gist ଓ କନ୍‌ଫ୍ଲିକ୍ଟ ସମାଧାନ"
    ),
    PRO_GHMGR_QUICK_COMMIT(
        "Quick Commit",
        "କ୍ୱିକ୍ କମିଟ୍"
    ),
    PRO_GHMGR_DELETE_BRANCH(
        "Delete Branch",
        "ବ୍ରାଞ୍ଚ ଡିଲିଟ୍"
    ),
    PRO_GHMGR_DELETE_BRANCH_CONFIRM(
        "Permanently delete this branch on GitHub? The default branch is protected.",
        "GitHub ରୁ ଏହି ବ୍ରାଞ୍ଚ ସ୍ଥାୟୀ ଭାବରେ ଡିଲିଟ୍ କରିବେ କି? ଡିଫଲ୍ଟ୍ ବ୍ରାଞ୍ଚ ସୁରକ୍ଷିତ ଅଛି।"
    ),
    PRO_GHMGR_DEFAULT_BRANCH_PROTECTED(
        "Default branch cannot be deleted",
        "ଡିଫଲ୍ଟ୍ ବ୍ରାଞ୍ଚ ଡିଲିଟ୍ କରିହେବ ନାହିଁ"
    ),
    PRO_GHMGR_PINNED_REPOS(
        "Pinned Repos",
        "ପିନ୍ ରିପୋ"
    ),
    PRO_GHMGR_CONFLICT_TITLE(
        "Conflict Resolution",
        "କନ୍‌ଫ୍ଲିକ୍ଟ ସମାଧାନ"
    ),
    PRO_GHMGR_KEEP_LOCAL(
        "Keep Local",
        "ଲୋକାଲ୍ ରଖନ୍ତୁ"
    ),
    PRO_GHMGR_USE_REMOTE(
        "Use Remote",
        "ରିମୋଟ୍ ନିଅନ୍ତୁ"
    );

    fun resolve(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> odia
        GuideLanguage.ENGLISH -> en
        GuideLanguage.BILINGUAL -> en
    }

    fun resolveSubtitle(language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> odia
        GuideLanguage.ENGLISH -> en
        GuideLanguage.BILINGUAL -> "$en • $odia"
    }
}

object IdeUiStrings {
    fun text(key: IdeStrKey, language: GuideLanguage): String = key.resolve(language)

    fun subtitle(key: IdeStrKey, language: GuideLanguage): String = key.resolveSubtitle(language)

    fun autosaveSubtitle(delayMs: Long, language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> "ଟାଇପ୍ ବନ୍ଦ କରିବାର ${delayMs}ms ପରେ ଆପେ ସେଭ୍ ହେବ"
        GuideLanguage.ENGLISH -> "Automatically save edits after ${delayMs}ms idle"
        GuideLanguage.BILINGUAL -> "Auto-save after ${delayMs}ms idle • ${delayMs}ms ପରେ ଆପେ ସେଭ୍"
    }

    fun chunksFoundLabel(count: Int, language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> "$count ଚଙ୍କ୍"
        else -> "$count Chunks"
    }

    fun applyAllChunksLabel(count: Int, language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> "ସବୁ ଲାଗୁ କରନ୍ତୁ ($count ଚଙ୍କ୍)"
        else -> "Apply All ($count Chunks)"
    }

    fun widgetCountSubtitle(fileName: String, widgetCount: Int, language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> "$fileName • $widgetCount ୱିଜେଟ୍"
        else -> "$fileName • $widgetCount widget(s)"
    }

    fun exitAppUnsavedBody(dirtyCount: Int, language: GuideLanguage): String = when (language) {
        GuideLanguage.ODIA -> "ଆପଣଙ୍କର $dirtyCount ଟି ଫାଇଲ୍ ଏପର୍ଯ୍ୟନ୍ତ ସେଭ୍ ହୋଇନାହିଁ। ତଥାପି CodeForge IDE ବନ୍ଦ କରିବେ କି?"
        GuideLanguage.ENGLISH -> "You have $dirtyCount unsaved file(s). Exit CodeForge IDE anyway?"
        GuideLanguage.BILINGUAL -> "You have $dirtyCount unsaved file(s) • $dirtyCount ଟି ଫାଇଲ୍ ସେଭ୍ ହୋଇନାହିଁ। ବନ୍ଦ କରିବେ କି?"
    }
}
