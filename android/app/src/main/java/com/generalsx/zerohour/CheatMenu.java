/*
**	Command & Conquer Generals Zero Hour(tm)
**	Copyright 2025 Electronic Arts Inc.
**
**	This program is free software: you can redistribute it and/or modify
**	it under the terms of the GNU General Public License as published by
**	the Free Software Foundation, either version 3 of the License, or
**	(at your option) any later version.
**
**	This program is distributed in the hope that it will be useful,
**	but WITHOUT ANY WARRANTY; without even the implied warranty of
**	MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
**	GNU General Public License for more details.
**
**	You should have received a copy of the GNU General Public License
**	along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.generalsx.zerohour;


// SIMPLE_TACTICAL_PALETTE_V1
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

// GeneralsX @feature Android cheat menu: a Cheat-Engine-style pop-up over the game.
//
// A small draggable CHEAT button floats over the game; tapping it opens/closes the panel.
// Every control here is drawn by hand (colored ON/OFF chips and +/- chips) instead of using the
// stock Switch/SeekBar widgets, which vanished under the app theme on a real device.
// Most cheats affect the local human player; NPC Stop is the explicit single-player exception
// for non-local AI objects. Nothing applies in LAN/online matches or replays.
// All methods run on the UI thread.
final class CheatMenu {

    private static final String TAG = "GXCheatMenu";
    // CYBER_HYBRID_UI_V2_APPLIED: presentation-only upgrade.

    // Keep in step with the ids in Common/GXCheats.h (the JNI pair is generic).
    private static final int SET_MAX_MONEY = 0;
    private static final int SET_FREEZE_MONEY = 1;
    private static final int SET_FAST_BUILD = 2;
    private static final int SET_ENERGY_FULL = 3;
    private static final int SET_ENERGY_BONUS = 4;
    private static final int SET_NO_COOLDOWN = 5;
    private static final int SET_REVEAL_MAP = 6;
    private static final int SET_HEALTH_BARS = 7;
    private static final int ACT_ADD_GENERAL_POINTS = 8;
    private static final int ACT_MAX_RANK = 9;
    private static final int ACT_REPAIR_ALL_BUILDINGS = 18;
    private static final int ACT_INSTANT_CAPTURE = 19;
    private static final int SET_BUILD_ANYWHERE = 20;
    private static final int SET_NPC_STOP = 21;
    private static final int SET_AUTO_HEAL_UNITS = 22;
    private static final int SET_AUTO_REPAIR_ALL = 23;
    private static final int ACT_HEAL_REPAIR_ALL = 24;
    private static final int SET_TURRET_FIRE_SPEED = 25;
    private static final int SET_TURRET_RANGE = 26;
    private static final int SET_TURRET_DETECTION = 27;
    private static final int SET_SPEED_MULT = 28;          // value 1..8 (1 = normal)
    private static final int SET_TURRET_ACCURACY = 29;     // perfect tracking for vehicles / structures
    private static final int SET_BUILD_ANYWHERE_EXT = 30;  // relaxed terrain/path restrictions
    private static final int SET_STEALTH_DETECTION = 31;   // continually reveal enemy stealth units
    private static final int SET_TURRET_DAMAGE_MULT = 32;   // turret / vehicle weapon damage multiplier
    private static final int SET_DAMAGE = 11;
    private static final int SET_FIRE_RATE = 12;
    private static final int SET_TOUGH = 13;
    private static final int SET_SPEED = 14;
    private static final int SET_ELITE = 15;
    private static final int SET_AIR_AMMO = 16;
    private static final int GENERAL_POINTS_PER_TAP = 5;
    private static final int QUERY_AVAILABLE = 0;
    private static final int QUERY_FLAGS = 1;
    private static final int QUERY_ENERGY_BONUS = 2;
    private static final int QUERY_SPEED_MULT = 3;
    private static final int QUERY_TURRET_RANGE_MULT = 4;
    private static final int QUERY_TURRET_DAMAGE_MULT = 5;
    private static final int QUERY_TURRET_FIRE_SPEED_MULT = 6;
    private static final int TURRET_MULT_MIN = 1;
    private static final int TURRET_MULT_MAX = 10;
    private static final int SPEED_MULT_MIN = 1;
    private static final int SPEED_MULT_MAX = 8;

    private static final int ENERGY_STEP = 100;  // kW per tap on + / -
    private static final int ENERGY_MAX = 2000;

    // CYBER_HYBRID_UI_V2 palette: cyan glass, deep navy, active neon green.
    private static final int COLOR_ON = 0xFF17A875;
    private static final int COLOR_OFF = 0xFF34465B;
    private static final int COLOR_BUTTON = 0xFF17364D;
    private static final int COLOR_CYAN = 0xFF24CFE8;
    private static final int COLOR_ACTION = 0xFF126C89;
    private static final int COLOR_POWER_RED = 0xFFE53E52;

    private final Activity activity;
    private final ViewGroup parent;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout toggleButton;
    private TextView toggleDot;
    private TextView toggleLabel;
    private TextView toggleCount;
    private LinearLayout panelRoot;
    private LinearLayout panel;
    private ScrollView panelScroll;
    private LinearLayout scrollContent;
    private LinearLayout footerContainer;
    private LinearLayout currentSection;
    private TextView activeCountText;
    private LinearLayout activeCountPill;
    private View activeCountDot;
    private TextView minimizeButton;
    private TextView disableAllButton;
    private TextView noteText;
    private View presetBar;
    private View accentBar;
    private View scrimView;
    private EditText searchInput;
    private TextView npcQuickButton;
    private TextView npcQuickState;
    private LinearLayout npcQuickContainer;
    private TextView rgbButton;
    private TextView powerModeBadge;
    private TextView brandMark;
    private float panelOpacity = 0.84f;
    private boolean rgbMode = true;
    private int lastThemePowerMode = -1;
    private final List<SearchableItem> searchableItems = new ArrayList<>();
    private int expandedPanelHeight;
    private boolean compactMode;
    private final List<LinearLayout> sectionContents = new ArrayList<>();
    private final List<LinearLayout> sectionCards = new ArrayList<>();
    private final List<TextView> sectionHeadings = new ArrayList<>();
    private final List<TextView> sectionBadges = new ArrayList<>();
    private final List<boolean[]> sectionExpandedStates = new ArrayList<>();
    private final List<String> sectionTitles = new ArrayList<>();
    private final List<ToggleRow> toggleRows = new ArrayList<>();
    private final List<QuickToggle> quickToggles = new ArrayList<>();
    private View quickAccessView;
    private TextView statusText;
    private ToggleRow maxMoney;
    private ToggleRow freezeMoney;
    private ToggleRow fastBuild;
    private ToggleRow energyFull;
    private ToggleRow noCooldown;
    private ToggleRow revealMap;
    private ToggleRow healthBars;
    private ToggleRow damage;
    private ToggleRow fireRate;
    private ToggleRow tough;
    private ToggleRow speed;
    private ToggleRow elite;
    private ToggleRow airAmmo;
    private ToggleRow buildAnywhere;
    private ToggleRow buildAnywhereExt;
    private ToggleRow npcStop;
    private ToggleRow autoHealUnits;
    private ToggleRow autoRepairAll;
    private ValueSlider energyBonusStepper;
    private ValueSlider unitSpeedStepper;
    private ValueSlider turretFireSpeedSlider;
    private ValueSlider turretRangeSlider;
    private ValueSlider turretDamageSlider;
    private ToggleRow turretDetection;
    private ToggleRow turretAccuracy;
    private ToggleRow stealthDetection;
    private TextView energyLabel;
    private TextView speedMultLabel;
    private final List<TextView> energyQuickChips = new ArrayList<>();
    private final List<TextView> opacityChips = new ArrayList<>();
    private final List<Float> opacityValues = new ArrayList<>();
    private int energyBonus;
    private int speedMult = SPEED_MULT_MIN;
    private boolean nativeMissing;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    // The preview animates only the panel chrome. Keep the native animation lightweight.
    private final Runnable rgbAnimation = new Runnable() {
        @Override public void run() {
            if (!isPanelShown() || !rgbMode || npcStop == null || npcStop.isOn()) return;
            updatePanelTheme();
            handler.postDelayed(this, 90);
        }
    };

    CheatMenu(Activity activity, ViewGroup parent) {
        this.activity = activity;
        this.parent = parent;
        build();
        handler.postDelayed(poll, 1000);
        // No onDestroy() hook in the activity is needed: stop polling when the button leaves the window.
        toggleButton.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { destroy(); }
        });
    }

    boolean isPanelShown() {
        return panelRoot != null && panelRoot.getVisibility() == View.VISIBLE;
    }

    void closePanel() {
        if (panelRoot != null) panelRoot.setVisibility(View.GONE);
        if (toggleButton != null) toggleButton.setVisibility(View.VISIBLE);
        if (scrimView != null) scrimView.setVisibility(View.GONE);
        handler.removeCallbacks(rgbAnimation);
        HotkeyOverlayView.setCheatMenuOpen(false);
    }

    void destroy() {
        handler.removeCallbacks(poll);
        handler.removeCallbacks(rgbAnimation);
        HotkeyOverlayView.setCheatMenuOpen(false);
    }

    // ---- native bridge ----
    // If the engine library lacks the JNI functions we keep the menu visible and SAY so in the
    // panel (and in logcat, tag GXCheatMenu) instead of hiding it: a hidden menu hides the bug.

    private void markNativeMissing(UnsatisfiedLinkError e) {
        if (!nativeMissing) {
            Log.e(TAG, "Cheat JNI functions not found in the loaded engine library", e);
        }
        nativeMissing = true;
    }

    private void set(int id, int value) {
        if (nativeMissing) {
            return;
        }
        try {
            GeneralsZHActivity.nativeCheatSet(id, value);
        } catch (UnsatisfiedLinkError e) {
            markNativeMissing(e);
        }
    }

    private int query(int id) {
        if (nativeMissing) {
            return 0;
        }
        try {
            return GeneralsZHActivity.nativeCheatQuery(id);
        } catch (UnsatisfiedLinkError e) {
            markNativeMissing(e);
            return 0;
        }
    }

    // ---- UI ----

    /** Outlined accordion card styled to match the VANCL CREATOR design preview. */
    private LinearLayout addSection(String titleText, boolean expandedInitially) {
        final LinearLayout sectionCard = new LinearLayout(activity);
        sectionCard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xB80B1A2B, 0xA8091422 });
        cardBg.setCornerRadius(dp(12));
        cardBg.setStroke(dp(1), expandedInitially ? 0x6B22D3EE : 0x2938BDF8);
        sectionCard.setBackground(cardBg);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dp(3);
        cardParams.bottomMargin = dp(4);
        sectionCards.add(sectionCard);
        sectionCard.setTag(titleText);

        final LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(8), dp(6), dp(8), dp(8));
        content.setVisibility(expandedInitially ? View.VISIBLE : View.GONE);

        final boolean[] expanded = new boolean[] { expandedInitially };
        sectionContents.add(content);
        sectionExpandedStates.add(expanded);
        sectionTitles.add(titleText);

        LinearLayout headerRow = new LinearLayout(activity);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(dp(11), dp(7), dp(9), dp(7));
        GradientDrawable headerBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { 0x8C14324A, 0x38101C2C });
        headerBg.setCornerRadius(dp(10));
        headerRow.setBackground(headerBg);
        headerRow.setClickable(true);
        headerRow.setFocusable(true);

        final TextView heading = new TextView(activity);
        sectionHeadings.add(heading);
        heading.setText((expanded[0] ? "▾  " : "▸  ") + titleText.toUpperCase(java.util.Locale.ROOT));
        heading.setTextColor(0xFFDFF7FF);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        heading.setLetterSpacing(0.035f);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.addView(heading, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = makeChip("0/0");
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        badge.setPadding(dp(7), dp(1), dp(7), dp(1));
        setChipColor(badge, COLOR_ACTION);
        sectionBadges.add(badge);
        headerRow.addView(badge, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(22)));

        View divider = new View(activity);
        divider.setBackgroundColor(expandedInitially ? 0x4022D3EE : 0x1822D3EE);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        sectionCard.addView(headerRow);
        sectionCard.addView(divider, dividerParams);
        sectionCard.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (scrollContent == null) throw new IllegalStateException("Scroll content must exist before sections");
        scrollContent.addView(sectionCard, cardParams);

        View.OnClickListener toggleSection = new View.OnClickListener() {
            @Override public void onClick(View v) {
                expanded[0] = !expanded[0];
                content.setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
                heading.setText((expanded[0] ? "▾  " : "▸  ") + titleText.toUpperCase(java.util.Locale.ROOT));
                GradientDrawable updatedCard = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] { 0xB80B1A2B, 0xA8091422 });
                updatedCard.setCornerRadius(dp(12));
                updatedCard.setStroke(dp(1), expanded[0] ? 0x6B22D3EE : 0x2938BDF8);
                sectionCard.setBackground(updatedCard);
            }
        };
        headerRow.setOnClickListener(toggleSection);
        heading.setOnClickListener(toggleSection);
        badge.setOnClickListener(toggleSection);
        return content;
    }

    /** Add a control to the current category; falls back to the panel for top-level controls. */
    private void addCurrentRow(View row) {
        LinearLayout target = currentSection != null ? currentSection : scrollContent;
        target.addView(row);
    }

    private void addCurrentRow(View row, LinearLayout.LayoutParams params) {
        LinearLayout target = currentSection != null ? currentSection : scrollContent;
        target.addView(row, params);
    }

    private final class SearchableItem {
        final View view;
        final View companion;
        final String text;
        final int sectionIndex;

        SearchableItem(View view, View companion, String text, int sectionIndex) {
            this.view = view;
            this.companion = companion;
            this.text = text == null ? "" : text.toLowerCase(java.util.Locale.ROOT);
            this.sectionIndex = sectionIndex;
        }
    }

    private void registerSearchable(View view, View companion, String text) {
        int sectionIndex = currentSection == null ? -1 : sectionContents.indexOf(currentSection);
        searchableItems.add(new SearchableItem(view, companion, text, sectionIndex));
    }

    private String subtitleFor(String label) {
        String key = label == null ? "" : label.toLowerCase(java.util.Locale.ROOT);
        if (key.contains("max money")) return "Automatically fill funds";
        if (key.contains("freeze money")) return "Money does not decrease";
        if (key.contains("full energy") || key.contains("full power")) return "Power supply always full";
        if (key.contains("fast build")) return "Build and train instantly";
        if (key.contains("no cooldown")) return "General powers have no cooldown";
        if (key.contains("build anywhere+")) return "Relaxed terrain and map-edge placement";
        if (key.contains("build anywhere")) return "Build anywhere on the map";
        if (key.contains("damage")) return "Increase unit or turret damage";
        if (key.contains("fire rate")) return "Fire faster";
        if (key.contains("tough")) return "Stronger armor and health";
        if (key.equals("speed")) return "Faster unit movement";
        if (key.contains("unit speed")) return "Set movement speed from 1x to 8x";
        if (key.contains("elite")) return "Automatic veterancy";
        if (key.contains("air ammo")) return "Aircraft never need to reload";
        if (key.contains("turret detection")) return "Double turret detection range";
        if (key.contains("perfect tracking")) return "Turrets never miss";
        if (key.contains("reveal map")) return "Reveal the entire fog of war";
        if (key.contains("health bars")) return "Show health bars for all units";
        if (key.contains("stealth detection")) return "Detect enemy stealth units";
        if (key.contains("npc stop")) return "Freeze all AI players in single-player";
        if (key.contains("auto heal")) return "Automatically heal units";
        if (key.contains("auto repair")) return "Automatically repair units and buildings";
        if (key.contains("energy bonus") || key.contains("extra power")) return "Add power production in kilowatts";
        if (key.contains("general points")) return "Add General points";
        if (key.contains("max rank")) return "Set your General to the highest rank";
        if (key.contains("repair")) return "Repair owned buildings";
        if (key.contains("capture")) return "Capture nearby neutral structures instantly";
        if (key.contains("heal")) return "Heal units and repair structures";
        if (key.contains("turret range")) return "Multiply turret weapon range";
        if (key.contains("turret fire speed")) return "Multiply turret rate of fire";
        return "Toggle this cheat option";
    }

    private void applySearchFilter(String queryText) {
        String q = queryText == null ? "" : queryText.trim().toLowerCase(java.util.Locale.ROOT);
        boolean searching = !q.isEmpty();
        boolean[] sectionMatches = new boolean[sectionContents.size()];
        for (SearchableItem item : searchableItems) {
            boolean sectionNameMatches = item.sectionIndex >= 0
                && item.sectionIndex < sectionTitles.size()
                && sectionTitles.get(item.sectionIndex).toLowerCase(java.util.Locale.ROOT).contains(q);
            boolean match = !searching || item.text.contains(q) || sectionNameMatches;
            item.view.setVisibility(match ? View.VISIBLE : View.GONE);
            if (item.companion != null) item.companion.setVisibility(match ? View.VISIBLE : View.GONE);
            if (match && item.sectionIndex >= 0 && item.sectionIndex < sectionMatches.length) {
                sectionMatches[item.sectionIndex] = true;
            }
        }
        for (int i = 0; i < sectionContents.size(); i++) {
            boolean show = !searching || sectionMatches[i];
            sectionCards.get(i).setVisibility(show ? View.VISIBLE : View.GONE);
            sectionHeadings.get(i).setVisibility(show && !compactMode ? View.VISIBLE : View.GONE);
            sectionContents.get(i).setVisibility(show && (searching || sectionExpandedStates.get(i)[0]) && !compactMode
                ? View.VISIBLE : View.GONE);
        }
        if (quickAccessView != null) quickAccessView.setVisibility(searching || compactMode ? View.GONE : View.VISIBLE);
        if (presetBar != null) presetBar.setVisibility(searching || compactMode ? View.GONE : View.VISIBLE);
        if (disableAllButton != null) disableAllButton.setVisibility(searching || compactMode ? View.GONE : View.VISIBLE);
        if (noteText != null) noteText.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (rgbButton != null && rgbButton.getParent() != null) {
            View footer = (View) rgbButton.getParent().getParent();
            if (footer != null) footer.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        }
    }

    /** Turns off toggle controls only. One-shot actions and the energy +/- amount are not executed. */
    private void addDisableAllButton() {
        TextView disableAll = makeChip("DISABLE ALL TOGGLES");
        disableAllButton = disableAll;
        GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xFF75404A, 0xFF4A252E });
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), 0xFFC97782);
        disableAll.setBackground(bg);
        disableAll.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        params.topMargin = dp(9);
        params.bottomMargin = dp(2);
        panel.addView(disableAll, params);
        disableAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (nativeMissing || query(QUERY_AVAILABLE) == 0) {
                    Toast.makeText(activity, R.string.cheat_status_unavailable, Toast.LENGTH_SHORT).show();
                    return;
                }
                for (ToggleRow toggle : toggleRows) toggle.disable();
                setSpeedMult(SPEED_MULT_MIN);
                Toast.makeText(activity, "All toggles turned OFF", Toast.LENGTH_SHORT).show();
                refresh();
            }
        });
    }

    private void styleHeaderButton(TextView button, int fill, int stroke) {
        GradientDrawable background = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { lighten(fill, 0.14f), darken(fill, 0.12f) });
        background.setCornerRadius(dp(8));
        background.setStroke(dp(1), stroke);
        button.setBackground(background);
        button.setTextColor(0xFFF4FBFF);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setElevation(dp(2));
    }

    private void updateActiveCount() {
        int active = 0;
        for (ToggleRow row : toggleRows) if (row.isOn()) active++;
        if (activeCountText != null) {
            activeCountText.setText(active + "/" + toggleRows.size());
            activeCountText.setContentDescription(active + " of " + toggleRows.size() + " cheats active");
        }
        for (int i = 0; i < sectionContents.size(); i++) {
            int on = 0, total = 0;
            for (ToggleRow row : toggleRows) {
                if (row.sectionIndex == i) {
                    total++;
                    if (row.isOn()) on++;
                }
            }
            if (i < sectionBadges.size()) {
                if ("INSTANT ACTIONS".equals(sectionTitles.get(i))) {
                    sectionBadges.get(i).setText("5 ACT");
                    sectionBadges.get(i).setVisibility(View.VISIBLE);
                } else {
                    sectionBadges.get(i).setText(on + "/" + total);
                    setChipColor(sectionBadges.get(i), on > 0 ? COLOR_ON : COLOR_ACTION);
                }
            }
        }
        if (toggleButton != null) {
            if (toggleLabel != null) toggleLabel.setText("CHEAT");
            if (toggleCount != null) {
                toggleCount.setText(String.valueOf(active));
                toggleCount.setVisibility(active > 0 ? View.VISIBLE : View.GONE);
                setChipColor(toggleCount, COLOR_ON);
            }
            if (toggleDot != null) toggleDot.setTextColor(active > 0 ? 0xFF34D399 : COLOR_CYAN);
            toggleButton.setContentDescription("Open cheat menu. " + active + " active cheats");
            GradientDrawable floating = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                active > 0
                    ? new int[] { 0xD10B2C2A, 0xC20A2728 }
                    : new int[] { 0xD10A1826, 0xC20A1C2A });
            floating.setCornerRadius(dp(24));
            floating.setStroke(dp(1), active > 0 ? 0xCC34D399 : 0x9C22D3EE);
            toggleButton.setBackground(floating);
            toggleButton.setElevation(dp(active > 0 ? 9 : 6));
        }
    }

    private void setCompactMode(boolean compact) {
        compactMode = compact;
        for (int i = 0; i < sectionContents.size(); i++) {
            if (compactMode) {
                sectionHeadings.get(i).setVisibility(View.GONE);
                sectionContents.get(i).setVisibility(View.GONE);
            } else {
                sectionHeadings.get(i).setVisibility(View.VISIBLE);
                sectionContents.get(i).setVisibility(
                    sectionExpandedStates.get(i)[0] ? View.VISIBLE : View.GONE);
            }
        }
        if (disableAllButton != null) disableAllButton.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (quickAccessView != null) quickAccessView.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (presetBar != null) presetBar.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (panelScroll != null) panelScroll.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (footerContainer != null) footerContainer.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (searchInput != null) searchInput.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (noteText != null) noteText.setVisibility(compactMode ? View.GONE : View.VISIBLE);
        if (rgbButton != null && rgbButton.getParent() instanceof View) {
            ((View) rgbButton.getParent()).setVisibility(compactMode ? View.GONE : View.VISIBLE);
        }
        if (minimizeButton != null) {
            minimizeButton.setText(compactMode ? "+" : "−");
            minimizeButton.setContentDescription(compactMode ? "Restore cheat panel" : "Minimize cheat panel");
        }
        if (panelRoot != null) {
            ViewGroup.LayoutParams raw = panelRoot.getLayoutParams();
            if (raw instanceof RelativeLayout.LayoutParams) {
                RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) raw;
                params.height = compactMode ? dp(118) : expandedPanelHeight;
                panelRoot.setLayoutParams(params);
            }
            if (panelScroll != null) panelScroll.scrollTo(0, 0);
            panelRoot.requestLayout();
            if (!compactMode && searchInput != null) {
                applySearchFilter(searchInput.getText().toString());
            }
        }
    }

    private void installPanelDrag(final View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private int startLeft, startTop;
            private boolean moved;
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (panelRoot == null || !(panelRoot.getLayoutParams() instanceof RelativeLayout.LayoutParams))
                    return false;
                RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) panelRoot.getLayoutParams();
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX(); downY = event.getRawY();
                        startLeft = panelRoot.getLeft(); startTop = panelRoot.getTop();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) > dp(5) || Math.abs(dy) > dp(5)) moved = true;
                        if (moved) {
                            int maxLeft = Math.max(0, parent.getWidth() - panelRoot.getWidth());
                            int maxTop = Math.max(0, parent.getHeight() - panelRoot.getHeight());
                            params.addRule(RelativeLayout.CENTER_IN_PARENT, 0);
                            params.addRule(RelativeLayout.ALIGN_PARENT_LEFT, 0);
                            params.addRule(RelativeLayout.ALIGN_PARENT_TOP, 0);
                            params.leftMargin = Math.max(0, Math.min(maxLeft, startLeft + (int) dx));
                            params.topMargin = Math.max(0, Math.min(maxTop, startTop + (int) dy));
                            panelRoot.setLayoutParams(params);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        return true;
                    default:
                        return true;
                }
            }
        });
    }

    private void build() {
        toggleButton = new LinearLayout(activity);
        toggleButton.setOrientation(LinearLayout.HORIZONTAL);
        toggleButton.setGravity(Gravity.CENTER_VERTICAL);
        toggleButton.setPadding(dp(10), 0, dp(11), 0);
        toggleButton.setAlpha(0.98f);
        toggleDot = new TextView(activity);
        toggleDot.setText("●");
        toggleDot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        toggleDot.setTextColor(COLOR_CYAN);
        toggleButton.addView(toggleDot, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        toggleLabel = new TextView(activity);
        toggleLabel.setText("CHEAT");
        toggleLabel.setTextColor(0xFFE6FBFF);
        toggleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        toggleLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toggleLabel.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams toggleLabelParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toggleLabelParams.leftMargin = dp(6);
        toggleLabelParams.rightMargin = dp(7);
        toggleButton.addView(toggleLabel, toggleLabelParams);

        toggleCount = makeChip("0");
        toggleCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        setChipColor(toggleCount, COLOR_ON);
        toggleCount.setVisibility(View.GONE);
        toggleButton.addView(toggleCount, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(20)));

        GradientDrawable chip = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xD10A1826, 0xC20A1C2A });
        chip.setStroke(dp(1), 0x9C22D3EE);
        chip.setCornerRadius(dp(24));
        toggleButton.setBackground(chip);
        toggleButton.setElevation(dp(8));
        toggleButton.setContentDescription("Open cheat menu");
        RelativeLayout.LayoutParams buttonParams = new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        buttonParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        buttonParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        buttonParams.leftMargin = dp(14);
        buttonParams.topMargin = dp(96);
        installDragAndTap(toggleButton);
        parent.addView(toggleButton, buttonParams);

        // Dim the game behind the panel, matching the supplied glass-overlay design.
        scrimView = new View(activity);
        scrimView.setBackgroundColor(0x47040A12);
        scrimView.setVisibility(View.GONE);
        scrimView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePanel(); }
        });
        RelativeLayout.LayoutParams scrimParams = new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        parent.addView(scrimView, Math.min(1, parent.getChildCount()), scrimParams);

        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable card = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] { 0xD60E1D2E, 0xEB070F1A });
        card.setStroke(dp(1), 0xFF2BCFEA);
        card.setCornerRadius(dp(18));
        panel.setBackground(card);
        panel.setElevation(dp(8));
        panel.setClipToOutline(true);
        panel.setClickable(true); // swallow touches so they do not reach the game underneath
        int pad = dp(14);
        panel.setPadding(0, 0, 0, 0);

        // CYBER_HYBRID_UI_V2: branded, draggable header and compact control buttons.
        final LinearLayout dragHandle = new LinearLayout(activity);
        dragHandle.setOrientation(LinearLayout.VERTICAL);
        dragHandle.setGravity(Gravity.CENTER_VERTICAL);
        dragHandle.setPadding(dp(2), dp(1), dp(2), dp(1));
        dragHandle.setClickable(true);

        TextView title = new TextView(activity);
        title.setText("VANCL CREATOR");
        title.setTextColor(0xFFF4FCFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setShadowLayer(4f, 0, 0, 0x5531DDF4);
        title.setLetterSpacing(0.04f);
        dragHandle.addView(title, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subtitle = new TextView(activity);
        SpannableString subtitleText = new SpannableString("TACTICAL OVERLAY  //  CYBER-HYBRID");
        int hybridStart = subtitleText.toString().indexOf("CYBER-HYBRID");
        subtitleText.setSpan(new ForegroundColorSpan(0xFF6EE7B7), hybridStart,
            hybridStart + "CYBER-HYBRID".length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        subtitle.setText(subtitleText);
        subtitle.setTextColor(0xFF71D9EC);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        subtitle.setPadding(0, dp(1), 0, 0);
        dragHandle.addView(subtitle, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout topBar = new LinearLayout(activity);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(12), dp(14), dp(10));
        brandMark = makeChip("V");
        brandMark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        brandMark.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        styleHeaderButton(brandMark, 0xFF164A60, 0xFF2DDBF2);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(dp(34), dp(36));
        brandParams.rightMargin = dp(8);
        topBar.addView(brandMark, brandParams);
        LinearLayout.LayoutParams dragParams = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(dragHandle, dragParams);

        LinearLayout headerControls = new LinearLayout(activity);
        headerControls.setOrientation(LinearLayout.HORIZONTAL);
        headerControls.setGravity(Gravity.CENTER_VERTICAL);
        powerModeBadge = makeChip("POWER MODE");
        powerModeBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        styleHeaderButton(powerModeBadge, 0xFF672C3C, 0xFFFF8297);
        powerModeBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams powerBadgeParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
        powerBadgeParams.rightMargin = dp(4);
        headerControls.addView(powerModeBadge, powerBadgeParams);
        minimizeButton = makeChip("−");
        minimizeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        styleHeaderButton(minimizeButton, COLOR_CYAN, 0xFF2BD5EC);
        headerControls.addView(minimizeButton, new LinearLayout.LayoutParams(dp(34), dp(32)));
        TextView closeButton = makeChip("×");
        closeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        styleHeaderButton(closeButton, 0xFF963D59, 0xFFFF86A5);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(34), dp(32));
        closeParams.leftMargin = dp(5);
        headerControls.addView(closeButton, closeParams);
        topBar.addView(headerControls, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(topBar);

        accentBar = new View(activity);
        GradientDrawable accentShape = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { 0xFF2EE6F4, 0xFF31D59B, 0x0031D59B });
        accentShape.setCornerRadius(dp(2));
        accentBar.setBackground(accentShape);
        LinearLayout.LayoutParams accentParams =
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        accentParams.topMargin = dp(7);
        accentParams.bottomMargin = dp(8);
        panel.addView(accentBar, 0, accentParams);

        // The search field and active count share a fixed toolbar, as in the HTML preview.
        statusText = new TextView(activity);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        statusText.setTextColor(0xFF8FB2C9);
        activeCountPill = new LinearLayout(activity);
        activeCountPill.setOrientation(LinearLayout.HORIZONTAL);
        activeCountPill.setGravity(Gravity.CENTER_VERTICAL);
        activeCountPill.setPadding(dp(10), 0, dp(11), 0);
        GradientDrawable countPillBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xA60A2C3E, 0x9920182A });
        countPillBg.setCornerRadius(dp(9));
        countPillBg.setStroke(dp(1), 0x6B22D3EE);
        activeCountPill.setBackground(countPillBg);
        activeCountDot = new View(activity);
        GradientDrawable activeDotBg = new GradientDrawable();
        activeDotBg.setShape(GradientDrawable.OVAL);
        activeDotBg.setColor(0xFF34D399);
        activeDotBg.setSize(dp(6), dp(6));
        activeCountDot.setBackground(activeDotBg);
        activeCountPill.addView(activeCountDot, new LinearLayout.LayoutParams(dp(6), dp(6)));
        activeCountText = new TextView(activity);
        activeCountText.setText("0/21");
        activeCountText.setTextColor(0xFFBDF4FF);
        activeCountText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        activeCountText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams countTextParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countTextParams.leftMargin = dp(6);
        activeCountPill.addView(activeCountText, countTextParams);

        searchInput = new EditText(activity);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(0xFFF0FAFF);
        searchInput.setHintTextColor(0xB38FB2C9);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setHint("⌕  Search cheats (e.g. money, turret, speed)...");
        searchInput.setContentDescription("Search cheats");
        searchInput.setPadding(dp(12), 0, dp(10), 0);
        GradientDrawable searchBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { 0x94060F1A, 0xA00B1827 });
        searchBg.setCornerRadius(dp(9));
        searchBg.setStroke(dp(1), 0x3D38BDF8);
        searchInput.setBackground(searchBg);

        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
            0, dp(32), 1f);
        searchParams.rightMargin = dp(8);
        toolbar.addView(searchInput, searchParams);
        toolbar.addView(activeCountPill, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
        panel.addView(toolbar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View toolbarDivider = new View(activity);
        toolbarDivider.setBackgroundColor(0x2438BDF8);
        panel.addView(toolbarDivider, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        panelScroll = new ScrollView(activity);
        panelScroll.setFillViewport(false);
        panelScroll.setClipToPadding(false);
        panelScroll.setVerticalScrollBarEnabled(false);
        panelScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        panelScroll.setBackgroundColor(Color.TRANSPARENT);
        scrollContent = new LinearLayout(activity);
        scrollContent.setOrientation(LinearLayout.VERTICAL);
        scrollContent.setPadding(dp(12), dp(10), dp(12), dp(12));
        panelScroll.addView(scrollContent, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(panelScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applySearchFilter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        minimizeButton.setContentDescription("Minimize or restore cheat panel");
        minimizeButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setCompactMode(!compactMode); }
        });
        closeButton.setContentDescription("Close cheat panel");
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePanel(); }
        });


        // Match the preview's accordion order: weapon control first and expanded.
        currentSection = addSection("TURRET & WEAPON CONTROL", true);
        turretDetection = addToggle("TURRET DETECTION X2", SET_TURRET_DETECTION);
        turretAccuracy = addToggle("PERFECT TRACKING (NO MISS)", SET_TURRET_ACCURACY);
        turretRangeSlider = addValueSlider("Turret Range", SET_TURRET_RANGE, QUERY_TURRET_RANGE_MULT);
        turretDamageSlider = addValueSlider("Turret Damage", SET_TURRET_DAMAGE_MULT, QUERY_TURRET_DAMAGE_MULT);
        turretFireSpeedSlider = addValueSlider("Turret Fire Speed", SET_TURRET_FIRE_SPEED, QUERY_TURRET_FIRE_SPEED_MULT);

        currentSection = addSection("ECONOMY & POWER", false);
        maxMoney = addToggle("MAX MONEY", SET_MAX_MONEY);
        freezeMoney = addToggle("FREEZE MONEY", SET_FREEZE_MONEY);
        energyFull = addToggle("FULL ENERGY", SET_ENERGY_FULL);
        energyBonusStepper = addValueSlider("Energy Bonus", SET_ENERGY_BONUS, QUERY_ENERGY_BONUS,
            0, 2000, 100, new int[] { 0, 500, 1000, 2000 }, true, false);

        currentSection = addSection("BUILD & SUPPORT", false);
        fastBuild = addToggle("FAST BUILD", SET_FAST_BUILD);
        noCooldown = addToggle("NO COOLDOWN", SET_NO_COOLDOWN);
        buildAnywhere = addToggle("BUILD ANYWHERE", SET_BUILD_ANYWHERE);
        buildAnywhereExt = addToggle("BUILD ANYWHERE+ (UNEVEN / MAP EDGE)", SET_BUILD_ANYWHERE_EXT);

        currentSection = addSection("COMBAT ENHANCEMENTS", false);
        damage = addToggle("DAMAGE", SET_DAMAGE);
        fireRate = addToggle("FIRE RATE", SET_FIRE_RATE);
        tough = addToggle("TOUGH", SET_TOUGH);
        speed = addToggle("SPEED", SET_SPEED);
        elite = addToggle("ELITE", SET_ELITE);
        airAmmo = addToggle("AIR AMMO", SET_AIR_AMMO);
        unitSpeedStepper = addValueSlider("Unit Speed", SET_SPEED_MULT, QUERY_SPEED_MULT,
            1, 8, 1, new int[] { 1, 2, 4, 8 }, false, true);

        currentSection = addSection("MAP & INFORMATION", false);
        revealMap = addToggle("REVEAL MAP", SET_REVEAL_MAP);
        healthBars = addToggle("HEALTH BARS", SET_HEALTH_BARS);
        stealthDetection = addToggle("STEALTH DETECTION (ENEMY UNITS)", SET_STEALTH_DETECTION);

        currentSection = addSection("UNIT & AI CONTROL", false);
        npcStop = addToggle("NPC STOP (ALLY + ENEMY)", SET_NPC_STOP);
        autoHealUnits = addToggle("AUTO HEAL UNITS", SET_AUTO_HEAL_UNITS);
        autoRepairAll = addToggle("AUTO REPAIR UNITS / BUILDINGS", SET_AUTO_REPAIR_ALL);

        currentSection = addSection("INSTANT ACTIONS", false);
        addActionRow();
        currentSection = null;
        addQuickAccess();
        addPresetBar();

        footerContainer = new LinearLayout(activity);
        footerContainer.setOrientation(LinearLayout.VERTICAL);
        footerContainer.setPadding(dp(14), dp(7), dp(14), dp(8));
        GradientDrawable footerBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0xA0050C16, 0xB80A1420 });
        footerBg.setStroke(dp(1), 0x2238BDF8);
        footerBg.setCornerRadius(dp(8));
        footerContainer.setBackground(footerBg);
        noteText = new TextView(activity);
        noteText.setText("CRAFTED BY VANCHRONOS  •  SINGLE PLAYER");
        noteText.setTextColor(0xFF6C9CAA);
        noteText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        noteText.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        noteText.setPadding(dp(2), dp(9), dp(2), dp(3));
        footerContainer.addView(noteText);

        LinearLayout appearanceRow = new LinearLayout(activity);
        appearanceRow.setOrientation(LinearLayout.HORIZONTAL);
        appearanceRow.setGravity(Gravity.CENTER_VERTICAL);
        appearanceRow.setPadding(0, dp(2), 0, dp(2));
        rgbButton = makeChip("RGB");
        rgbButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        rgbButton.setContentDescription("Toggle RGB color mode");
        rgbButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                rgbMode = !rgbMode;
                handler.removeCallbacks(rgbAnimation);
                if (rgbMode && isPanelShown() && npcStop != null && !npcStop.isOn()) {
                    handler.postDelayed(rgbAnimation, 90);
                }
                updateAppearanceControls();
                updatePanelTheme();
                Toast.makeText(activity, "RGB Mode: " + (rgbMode ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams rgbParams = new LinearLayout.LayoutParams(dp(62), dp(30));
        rgbParams.rightMargin = dp(5);
        appearanceRow.addView(rgbButton, rgbParams);

        TextView glassLabel = new TextView(activity);
        glassLabel.setText("GLASS");
        glassLabel.setTextColor(0xFF8CA9BA);
        glassLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        glassLabel.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams glassLabelParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glassLabelParams.rightMargin = dp(5);
        appearanceRow.addView(glassLabel, glassLabelParams);
        for (final float alpha : new float[] { 0.72f, 0.84f, 0.96f }) {
            final TextView alphaChip = makeChip(Math.round(alpha * 100) + "%");
            alphaChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            alphaChip.setContentDescription("Panel opacity " + Math.round(alpha * 100) + " percent");
            LinearLayout.LayoutParams alphaParams = new LinearLayout.LayoutParams(0, dp(30), 1f);
            alphaParams.leftMargin = dp(2);
            appearanceRow.addView(alphaChip, alphaParams);
            opacityChips.add(alphaChip);
            opacityValues.add(alpha);
            alphaChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    panelOpacity = alpha;
                    updateAppearanceControls();
                    updatePanelTheme();
                }
            });
        }
        footerContainer.addView(appearanceRow);
        panel.addView(footerContainer, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int screenWidth = activity.getResources().getDisplayMetrics().widthPixels;
        int displayHeight = activity.getResources().getDisplayMetrics().heightPixels;
        int availableHeight = parent.getHeight() > 0 ? parent.getHeight() : displayHeight;
        int panelWidth = Math.min(dp(500), Math.max(dp(260), screenWidth - dp(24)));
        expandedPanelHeight = Math.max(dp(180), Math.min(dp(720), availableHeight - dp(28)));
        panelRoot = panel;
        RelativeLayout.LayoutParams panelParams =
            new RelativeLayout.LayoutParams(panelWidth, expandedPanelHeight);
        panelParams.addRule(RelativeLayout.CENTER_IN_PARENT);
        panelRoot.setVisibility(View.GONE);
        parent.addView(panelRoot, panelParams);
        installPanelDrag(dragHandle);
        updateAppearanceControls();
        updateEnergyLabel();
        updateSpeedMultLabel();
        updatePanelTheme();
        updateActiveCount();
        applySearchFilter("");
        refresh();
    }


    /** Default turret stepper configuration from the preview. */
    private ValueSlider addValueSlider(String title, int setId, int queryId) {
        return addValueSlider(title, setId, queryId, 1, 10, 1,
            new int[] { 1, 3, 5, 10 }, false, false);
    }

    /** Creates the segmented hybrid stepper used by all five numeric controls. */
    private ValueSlider addValueSlider(String title, int setId, int queryId,
                                       int min, int max, int step, int[] jumps,
                                       boolean powerValue, boolean speedValue) {
        ValueSlider slider = new ValueSlider(title, setId, queryId, min, max, step,
            jumps, powerValue, speedValue);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(3);
        params.bottomMargin = dp(4);
        addCurrentRow(slider.root, params);
        registerSearchable(slider.root, null, title + " " + subtitleFor(title));
        return slider;
    }

    private final class ValueSlider {
        final LinearLayout root;
        final TextView valueText;
        final LinearLayout segmentBar;
        final List<View> segmentViews = new ArrayList<>();
        final List<Integer> segmentValues = new ArrayList<>();
        final List<Float> segmentRatios = new ArrayList<>();
        final List<TextView> quickChips = new ArrayList<>();
        final int setId;
        final int queryId;
        final int min;
        final int max;
        final int step;
        final int[] jumps;
        final boolean powerValue;
        final boolean speedValue;
        int value;

        ValueSlider(String title, int setId, int queryId, int min, int max, int step,
                    int[] jumps, boolean powerValue, boolean speedValue) {
            this.setId = setId;
            this.queryId = queryId;
            this.min = min;
            this.max = max;
            this.step = step;
            this.jumps = jumps.clone();
            this.powerValue = powerValue;
            this.speedValue = speedValue;
            this.value = min;

            root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(10), dp(7), dp(10), dp(7));
            GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { 0x4D10253A, 0x35101B2B });
            background.setCornerRadius(dp(10));
            background.setStroke(dp(1), 0x3038BDF8);
            root.setBackground(background);

            LinearLayout header = new LinearLayout(activity);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = new TextView(activity);
            label.setText(title);
            label.setTextColor(0xFFDAEDF8);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            header.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            valueText = makeChip(formatValue(min));
            valueText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            setChipColor(valueText, COLOR_BUTTON);
            header.addView(valueText, new LinearLayout.LayoutParams(
                dp(powerValue ? 78 : 54), dp(26)));
            root.addView(header);

            LinearLayout controls = new LinearLayout(activity);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams controlParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(26));
            controlParams.topMargin = dp(6);
            controlParams.bottomMargin = dp(6);

            TextView minus = makeChip("−");
            minus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            minus.setContentDescription("Decrease " + title);
            setChipColor(minus, COLOR_BUTTON);
            minus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setValue(value - ValueSlider.this.step, true); }
            });
            LinearLayout.LayoutParams stepButtonParams = new LinearLayout.LayoutParams(dp(34), dp(30));
            stepButtonParams.rightMargin = dp(5);
            controls.addView(minus, stepButtonParams);

            segmentBar = new LinearLayout(activity);
            segmentBar.setOrientation(LinearLayout.HORIZONTAL);
            segmentBar.setGravity(Gravity.CENTER_VERTICAL);
            int segmentCount = powerValue ? 10 : (max - min) / step + 1;
            for (int i = 1; i <= segmentCount; i++) {
                final int targetValue;
                final float ratio = i / (float) segmentCount;
                if (powerValue) {
                    targetValue = Math.round((max * ratio) / step) * step;
                } else {
                    targetValue = min + (i - 1) * step;
                }
                View segment = new View(activity);
                segment.setContentDescription(title + " " + formatValue(targetValue));
                LinearLayout.LayoutParams segmentParams = new LinearLayout.LayoutParams(0,
                    dp(22), 1f);
                segmentParams.leftMargin = dp(1);
                segmentParams.rightMargin = dp(1);
                segmentBar.addView(segment, segmentParams);
                segmentViews.add(segment);
                segmentValues.add(targetValue);
                segmentRatios.add(ratio);
                segment.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (powerValue && value == targetValue) setValue(0, true);
                        else setValue(targetValue, true);
                    }
                });
            }
            controls.addView(segmentBar, new LinearLayout.LayoutParams(0, dp(22), 1f));

            TextView plus = makeChip("+");
            plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            plus.setContentDescription("Increase " + title);
            setChipColor(plus, COLOR_BUTTON);
            plus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setValue(value + ValueSlider.this.step, true); }
            });
            LinearLayout.LayoutParams plusParams = new LinearLayout.LayoutParams(dp(34), dp(30));
            plusParams.leftMargin = dp(5);
            controls.addView(plus, plusParams);
            root.addView(controls, controlParams);

            LinearLayout jumpsRow = new LinearLayout(activity);
            jumpsRow.setOrientation(LinearLayout.HORIZONTAL);
            jumpsRow.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            for (final int jump : this.jumps) {
                TextView chip = makeChip(powerValue
                    ? (jump == 0 ? "0" : "+" + jump)
                    : jump + "x");
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
                LinearLayout.LayoutParams jumpParams = new LinearLayout.LayoutParams(
                    0, dp(23), 1f);
                jumpParams.leftMargin = dp(2);
                jumpParams.rightMargin = dp(2);
                jumpsRow.addView(chip, jumpParams);
                quickChips.add(chip);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { setValue(jump, true); }
                });
            }
            root.addView(jumpsRow);
            setValue(min, false);
        }

        private String formatValue(int next) {
            if (powerValue) return next == 0 ? "0 kW" : "+" + next + " kW";
            return next + "x";
        }

        void setValue(int next, boolean send) {
            int clamped = Math.max(min, Math.min(max, next));
            clamped = min + Math.round((clamped - min) / (float) step) * step;
            clamped = Math.max(min, Math.min(max, clamped));
            boolean changed = clamped != value;
            value = clamped;
            valueText.setText(formatValue(value));
            valueText.setContentDescription("Current value " + formatValue(value));
            boolean powerMode = npcStop != null && npcStop.isOn();
            if (powerMode) {
                GradientDrawable valueBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] { 0xFF7F1D35, 0xFF450A16 });
                valueBg.setCornerRadius(dp(7));
                valueBg.setStroke(dp(1), 0xCCFDA4AF);
                valueText.setBackground(valueBg);
                valueText.setTextColor(0xFFFFD7DE);
            } else {
                setChipColor(valueText, value > min ? COLOR_ON : COLOR_BUTTON);
            }

            for (int i = 0; i < segmentViews.size(); i++) {
                int target = segmentValues.get(i);
                boolean lit = powerValue ? value >= target && target > 0 : value >= target;
                boolean high = lit && segmentRatios.get(i) >= 0.7f;
                int[] segmentColors = !lit
                    ? new int[] { 0x8C182A3C, 0x80101B2B }
                    : (powerMode
                        ? new int[] { 0xFFFB7185, 0xFFB91C1C }
                        : (high
                            ? new int[] { 0xFF34D399, 0xFF059669 }
                            : new int[] { 0xFF22D3EE, 0xFF0D9488 }));
                GradientDrawable segmentBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, segmentColors);
                segmentBg.setCornerRadius(dp(4));
                segmentBg.setStroke(dp(1), lit
                    ? (powerMode ? 0xCCFECACA : (high ? 0xB8A7F3D0 : 0xA8A5F3FC))
                    : 0x336496B9);
                segmentViews.get(i).setBackground(segmentBg);
            }
            for (int i = 0; i < quickChips.size(); i++) {
                int jump = jumps[i];
                boolean active = value == jump;
                int[] jumpColors = active
                    ? (powerMode
                        ? new int[] { 0xFFEF4444, 0xFFB91C1C }
                        : new int[] { 0xFF34D399, 0xFF059669 })
                    : new int[] { 0x99101F30, 0x80101A28 };
                GradientDrawable chipBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, jumpColors);
                chipBg.setCornerRadius(dp(6));
                chipBg.setStroke(dp(1), active
                    ? (powerMode ? 0xFFFDA4AF : 0xFF34D399)
                    : 0x3838BDF8);
                quickChips.get(i).setBackground(chipBg);
                quickChips.get(i).setTextColor(active
                    ? (powerMode ? Color.WHITE : 0xFF06211C) : 0xFF8FB2C9);
            }
            if (powerValue) energyBonus = value;
            if (speedValue) speedMult = value;
            if (send && changed) set(setId, value);
        }
    }

    /** Draws the slider track and thumb manually so it remains visible with the game theme. */
    private final class SliderTrack extends View {
        private final ValueSlider owner;
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SliderTrack(ValueSlider owner) {
            super(activity);
            this.owner = owner;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            basePaint.setColor(0xFF23374A);
            fillPaint.setColor(0xFF25CFE7);
            tickPaint.setColor(0xFF7897A7);
            thumbPaint.setColor(0xFFF1FCFF);
            thumbBorderPaint.setColor(0xFF16B9D5);
            thumbBorderPaint.setStyle(Paint.Style.STROKE);
            thumbBorderPaint.setStrokeWidth(dp(2));
            setClickable(true);
            setFocusable(true);
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = resolveSize(dp(280), widthMeasureSpec);
            int height = resolveSize(dp(35), heightMeasureSpec);
            setMeasuredDimension(width, height);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float left = dp(12);
            float right = Math.max(left + dp(30), getWidth() - dp(12));
            float y = getHeight() * 0.5f;
            float ratio = (owner.value - TURRET_MULT_MIN) / (float)(TURRET_MULT_MAX - TURRET_MULT_MIN);
            float thumbX = left + (right - left) * ratio;
            float halfTrack = dp(3);
            canvas.drawRoundRect(new RectF(left, y - halfTrack, right, y + halfTrack),
                halfTrack, halfTrack, basePaint);
            canvas.drawRoundRect(new RectF(left, y - halfTrack, thumbX, y + halfTrack),
                halfTrack, halfTrack, fillPaint);
            for (int i = 0; i < TURRET_MULT_MAX; i++) {
                float tickX = left + (right - left) * i / (float)(TURRET_MULT_MAX - 1);
                canvas.drawCircle(tickX, y, dp(2), tickPaint);
            }
            canvas.drawCircle(thumbX, y, dp(9), thumbPaint);
            canvas.drawCircle(thumbX, y, dp(9), thumbBorderPaint);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                    || action == MotionEvent.ACTION_UP) {
                float left = dp(12);
                float right = Math.max(left + dp(30), getWidth() - dp(12));
                float ratio = Math.max(0f, Math.min(1f, (event.getX() - left) / (right - left)));
                int value = TURRET_MULT_MIN + Math.round(ratio * (TURRET_MULT_MAX - TURRET_MULT_MIN));
                owner.setValue(value, true);
                if (action == MotionEvent.ACTION_DOWN) return true;
                if (action == MotionEvent.ACTION_UP) {
                    performClick();
                    return true;
                }
                return true;
            }
            return action == MotionEvent.ACTION_CANCEL;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }

    /** Compact one-tap profiles matching the Vancl Creator design reference. */
    private void addPresetBar() {
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(2), 0, dp(5));
        String[] names = { "SKIRMISH", "SANDBOX", "STEALTH", "RESET ALL" };
        final int[] fills = { 0xFF15566C, 0xFF1A654D, 0xFF4C3E79, 0xFF7D2939 };
        for (int i = 0; i < names.length; i++) {
            final String mode = names[i];
            TextView chip = makeChip(mode);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            chip.setMaxLines(1);
            setChipColor(chip, fills[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
            if (i > 0) lp.leftMargin = dp(4);
            bar.addView(chip, lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { applyPreset(mode); }
            });
        }
        presetBar = bar;
        if (scrollContent != null) scrollContent.addView(bar);
    }

    private void applyPreset(String mode) {
        if (nativeMissing || query(QUERY_AVAILABLE) == 0) {
            Toast.makeText(activity, R.string.cheat_status_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        // Presets use stable native IDs, never display labels. This keeps them working
        // when Android selects a locale-specific resource file.
        final int[] enabledIds;
        final int newSpeed, newRange, newDamage, newFire, newEnergy;
        if ("SKIRMISH".equals(mode)) {
            enabledIds = new int[] {
                SET_MAX_MONEY, SET_FAST_BUILD, SET_NO_COOLDOWN, SET_REVEAL_MAP,
                SET_TURRET_ACCURACY, SET_STEALTH_DETECTION
            };
            newSpeed = 1; newRange = 2; newDamage = 2; newFire = 2; newEnergy = 500;
        } else if ("SANDBOX".equals(mode)) {
            enabledIds = new int[] {
                SET_MAX_MONEY, SET_FREEZE_MONEY, SET_ENERGY_FULL, SET_FAST_BUILD,
                SET_NO_COOLDOWN, SET_BUILD_ANYWHERE, SET_BUILD_ANYWHERE_EXT,
                SET_REVEAL_MAP, SET_HEALTH_BARS, SET_ELITE, SET_AUTO_REPAIR_ALL
            };
            newSpeed = 3; newRange = 5; newDamage = 5; newFire = 5; newEnergy = 2000;
        } else if ("STEALTH".equals(mode)) {
            enabledIds = new int[] {
                SET_REVEAL_MAP, SET_STEALTH_DETECTION, SET_TURRET_ACCURACY,
                SET_TURRET_DETECTION, SET_AIR_AMMO
            };
            newSpeed = 2; newRange = 3; newDamage = 1; newFire = 2; newEnergy = 0;
        } else {
            // RESET ALL
            enabledIds = new int[0];
            newSpeed = 1; newRange = 1; newDamage = 1; newFire = 1; newEnergy = 0;
        }

        for (ToggleRow row : toggleRows) {
            boolean turnOn = false;
            for (int enabledId : enabledIds) {
                if (row.id == enabledId) {
                    turnOn = true;
                    break;
                }
            }
            row.setOn(turnOn);
            set(row.id, turnOn ? 1 : 0);
        }
        unitSpeedStepper.setValue(newSpeed, true);
        turretRangeSlider.setValue(newRange, true);
        turretDamageSlider.setValue(newDamage, true);
        turretFireSpeedSlider.setValue(newFire, true);
        energyBonusStepper.setValue(newEnergy, true);
        updateActiveCount();
        updateQuickToggleStates();
        updatePanelTheme();
        Toast.makeText(activity, "VANCL CREATOR • " + mode, Toast.LENGTH_SHORT).show();
    }

    /** Preview-matched quick activation header, dedicated NPC STOP row and 3-column shortcut grid. */
    private void addQuickAccess() {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, 0, dp(3));

        LinearLayout quickHeader = new LinearLayout(activity);
        quickHeader.setOrientation(LinearLayout.HORIZONTAL);
        quickHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = new TextView(activity);
        heading.setText("QUICK ACTIVATION");
        heading.setTextColor(0xFF8DEEFF);
        heading.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        heading.setLetterSpacing(0.06f);
        quickHeader.addView(heading, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hint = new TextView(activity);
        hint.setText("TAP TO TOGGLE");
        hint.setTextColor(0xFF7893A4);
        hint.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        quickHeader.addView(hint);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.bottomMargin = dp(7);
        box.addView(quickHeader, headerParams);

        npcQuickContainer = new LinearLayout(activity);
        npcQuickContainer.setOrientation(LinearLayout.HORIZONTAL);
        npcQuickContainer.setGravity(Gravity.CENTER_VERTICAL);
        npcQuickContainer.setPadding(dp(10), dp(4), dp(8), dp(4));
        GradientDrawable npcBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { 0xB61A2635, 0x8C111A27 });
        npcBg.setCornerRadius(dp(10));
        npcBg.setStroke(dp(1), 0x557C3E50);
        npcQuickContainer.setBackground(npcBg);
        npcQuickContainer.setMinimumHeight(dp(40));

        npcQuickButton = new TextView(activity);
        npcQuickButton.setText("⚡  NPC STOP (ALLY + ENEMY)");
        npcQuickButton.setTextColor(0xFFE6F3FC);
        npcQuickButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        npcQuickButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        npcQuickButton.setGravity(Gravity.CENTER_VERTICAL);
        npcQuickButton.setBackgroundColor(Color.TRANSPARENT);
        npcQuickButton.setContentDescription("Toggle NPC STOP for allies and enemies");
        npcQuickContainer.addView(npcQuickButton, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        npcQuickState = makeChip("OFF");
        npcQuickState.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        npcQuickState.setPadding(dp(8), 0, dp(8), 0);
        npcQuickContainer.addView(npcQuickState, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(25)));
        LinearLayout.LayoutParams npcParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        npcParams.bottomMargin = dp(7);
        box.addView(npcQuickContainer, npcParams);
        View.OnClickListener toggleNpc = new View.OnClickListener() {
            @Override public void onClick(View v) { if (npcStop != null) npcStop.toggle(); }
        };
        npcQuickContainer.setOnClickListener(toggleNpc);
        npcQuickButton.setOnClickListener(toggleNpc);
        npcQuickState.setOnClickListener(toggleNpc);

        quickToggles.add(new QuickToggle("MAX MONEY", maxMoney));
        quickToggles.add(new QuickToggle("FAST BUILD", fastBuild));
        quickToggles.add(new QuickToggle("NO COOLDOWN", noCooldown));
        quickToggles.add(new QuickToggle("REVEAL MAP", revealMap));
        quickToggles.add(new QuickToggle("PERFECT TRACKING", turretAccuracy));
        quickToggles.add(new QuickToggle("STEALTH DETECTION", stealthDetection));

        float screenWidthDp = activity.getResources().getDisplayMetrics().widthPixels
            / activity.getResources().getDisplayMetrics().density;
        final int quickColumns = screenWidthDp <= 440f ? 2 : 3;
        for (int start = 0; start < quickToggles.size(); start += quickColumns) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (start > 0) rowParams.topMargin = dp(6);
            for (int i = start; i < Math.min(start + quickColumns, quickToggles.size()); i++) {
                QuickToggle quick = quickToggles.get(i);
                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(0, dp(38), 1f);
                if (i > start) chipParams.leftMargin = dp(6);
                row.addView(quick.chip, chipParams);
            }
            box.addView(row, rowParams);
        }
        quickAccessView = box;
        if (scrollContent != null) scrollContent.addView(box, 0);
        updateQuickToggleStates();
        updatePanelTheme();
    }

    private final class QuickToggle {
        final String title;
        final ToggleRow target;
        final TextView chip;

        QuickToggle(String title, final ToggleRow target) {
            this.title = title;
            this.target = target;
            chip = makeChip(title);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            chip.setMaxLines(2);
            chip.setMinHeight(dp(38));
            chip.setPadding(dp(3), dp(3), dp(3), dp(3));
            chip.setContentDescription("Toggle " + title);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { target.toggle(); }
            });
            update();
        }

        void update() {
            boolean enabled = target != null && target.isOn();
            chip.setText(title);
            chip.setTextColor(enabled ? 0xFFECFFF8 : 0xFFC8DCE9);
            GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                enabled
                    ? new int[] { 0x6B10765D, 0x5C0D3E43 }
                    : new int[] { 0x94121F30, 0x80101A28 });
            background.setCornerRadius(dp(9));
            background.setStroke(dp(1), enabled ? 0xB834D399 : 0x4064A0C3);
            chip.setBackground(background);
            chip.setElevation(dp(0));
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(enabled ? 0xFF34D399 : 0x738FB2C9);
            dot.setSize(dp(6), dp(6));
            chip.setCompoundDrawables(dot, null, null, null);
            chip.setCompoundDrawablePadding(dp(4));
        }
    }

    private void updateQuickToggleStates() {
        for (QuickToggle quick : quickToggles) quick.update();
    }

    /** Preview-style compact toggle row with a real sliding pill switch. */
    private final class ToggleRow {
        private final int id;
        private final CharSequence labelText;
        private final int sectionIndex;
        private final LinearLayout row;
        private final FrameLayout switchControl;
        private final View switchThumb;
        private boolean on;
        private boolean styleInitialized;
        private boolean lastStyledOn;
        private boolean lastStyledPowerMode;

        ToggleRow(int labelRes, final int id) { this(activity.getText(labelRes), id); }

        ToggleRow(CharSequence labelText, final int id) {
            this.id = id;
            this.labelText = labelText;
            this.sectionIndex = currentSection == null ? -1 : sectionContents.indexOf(currentSection);
            row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(38));
            row.setPadding(dp(9), dp(5), dp(9), dp(5));
            row.setClickable(true);
            row.setFocusable(true);

            LinearLayout labelStack = new LinearLayout(activity);
            labelStack.setOrientation(LinearLayout.VERTICAL);
            labelStack.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = new TextView(activity);
            label.setText(labelText);
            label.setTextColor(0xFFE4F2FA);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            label.setMaxLines(2);
            labelStack.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView subtitle = new TextView(activity);
            subtitle.setText(subtitleFor(labelText.toString()));
            subtitle.setTextColor(0xFF8FB2C9);
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            subtitle.setMaxLines(2);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subtitleParams.topMargin = dp(1);
            labelStack.addView(subtitle, subtitleParams);
            row.addView(labelStack, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            switchControl = new FrameLayout(activity);
            switchControl.setContentDescription(labelText + " toggle");
            FrameLayout.LayoutParams trackParams = new FrameLayout.LayoutParams(dp(40), dp(22));
            switchControl.setLayoutParams(trackParams);
            switchThumb = new View(activity);
            GradientDrawable thumbBg = new GradientDrawable();
            thumbBg.setShape(GradientDrawable.OVAL);
            thumbBg.setColor(0xFFF3FBFF);
            thumbBg.setStroke(dp(1), 0x6638BDF8);
            switchThumb.setBackground(thumbBg);
            FrameLayout.LayoutParams thumbParams = new FrameLayout.LayoutParams(dp(16), dp(16),
                Gravity.LEFT | Gravity.CENTER_VERTICAL);
            thumbParams.leftMargin = dp(2);
            switchControl.addView(switchThumb, thumbParams);
            LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(dp(40), dp(22));
            switchParams.leftMargin = dp(9);
            row.addView(switchControl, switchParams);

            toggleRows.add(this);
            View.OnClickListener flip = new View.OnClickListener() {
                @Override public void onClick(View v) { toggle(); }
            };
            row.setOnClickListener(flip);
            switchControl.setOnClickListener(flip);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(2);
            rowParams.bottomMargin = dp(2);
            addCurrentRow(row, rowParams);
            registerSearchable(row, null,
                labelText.toString() + " " + subtitleFor(labelText.toString()));
            setOn(false);
        }

        void setOn(boolean value) {
            on = value;
            applyMode(npcStop != null && npcStop.isOn());
        }

        void applyMode(boolean powerMode) {
            if (styleInitialized && lastStyledOn == on && lastStyledPowerMode == powerMode) return;
            styleInitialized = true;
            lastStyledOn = on;
            lastStyledPowerMode = powerMode;
            int background = on
                ? (powerMode ? 0x423F1A2B : 0x59204F4B)
                : 0x70203043;
            int border = on
                ? (powerMode ? 0xA8FB7185 : 0xA834D399)
                : 0x3038BDF8;
            GradientDrawable rowBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] { background, 0x30101B2B });
            rowBg.setCornerRadius(dp(9));
            rowBg.setStroke(dp(1), border);
            row.setBackground(rowBg);

            int[] trackColors = on
                ? (powerMode
                    ? new int[] { 0xFFE34D67, 0xFF9F2444 }
                    : new int[] { 0xFF34D399, 0xFF0D9488 })
                : new int[] { 0xFF334B62, 0xFF25384D };
            GradientDrawable trackBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, trackColors);
            trackBg.setCornerRadius(dp(20));
            trackBg.setStroke(dp(1), on ? (powerMode ? 0xCCFDA4AF : 0xCC6EE7B7) : 0x6682A5BE);
            switchControl.setBackground(trackBg);
            FrameLayout.LayoutParams thumbParams =
                (FrameLayout.LayoutParams) switchThumb.getLayoutParams();
            thumbParams.leftMargin = dp(on ? 21 : 2);
            thumbParams.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
            switchThumb.setLayoutParams(thumbParams);
            switchControl.setContentDescription(labelText + (on ? " active" : " off"));
        }

        void toggle() {
            setOn(!on);
            set(id, on ? 1 : 0);
            updateActiveCount();
            updateQuickToggleStates();
            updatePanelTheme();
            handler.removeCallbacks(rgbAnimation);
            if (rgbMode && isPanelShown() && npcStop != null && !npcStop.isOn()) {
                handler.postDelayed(rgbAnimation, 90);
            }
        }

        boolean isOn() { return on; }

        void disable() {
            setOn(false);
            set(id, 0);
        }
    }

    private ToggleRow addToggle(int labelRes, int id) {
        return new ToggleRow(labelRes, id);
    }

    private ToggleRow addToggle(String labelText, int id) {
        return new ToggleRow(labelText, id);
    }

    /** Extra power: label with  [-]  [+]  chips, 100 kW per tap. */
    private void addEnergyRow() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(44));

        energyLabel = new TextView(activity);
        energyLabel.setTextColor(Color.WHITE);
        energyLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(energyLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView minus = makeChip("-");
        setChipColor(minus, COLOR_BUTTON);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeEnergy(-ENERGY_STEP); }
        });
        LinearLayout.LayoutParams minusParams = new LinearLayout.LayoutParams(dp(40), dp(32));
        minusParams.rightMargin = dp(6);
        row.addView(minus, minusParams);

        TextView plus = makeChip("+");
        setChipColor(plus, COLOR_BUTTON);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeEnergy(ENERGY_STEP); }
        });
        row.addView(plus, new LinearLayout.LayoutParams(dp(40), dp(32)));

        addCurrentRow(row);
        registerSearchable(row, null, "energy bonus extra power power production");
        LinearLayout jumps = new LinearLayout(activity);
        jumps.setOrientation(LinearLayout.HORIZONTAL);
        jumps.setPadding(dp(4), dp(1), dp(4), dp(3));
        final int[] amounts = { 0, 500, 1000, 2000 };
        for (final int amount : amounts) {
            TextView chip = makeChip(amount == 0 ? "0" : "+" + amount);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1f);
            p.leftMargin = dp(2);
            p.rightMargin = dp(2);
            jumps.addView(chip, p);
            energyQuickChips.add(chip);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    energyBonus = amount;
                    set(SET_ENERGY_BONUS, energyBonus);
                    updateEnergyLabel();
                }
            });
        }
        addCurrentRow(jumps);
        registerSearchable(jumps, null, "energy bonus extra power 0 500 1000 2000");
        updateEnergyLabel();
    }

    /** Unit speed selector, 1x..8x. The native side applies the value on its logic thread. */
    private void addSpeedMultRow() {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(44));
        header.setPadding(dp(8), dp(3), dp(6), dp(3));

        speedMultLabel = new TextView(activity);
        speedMultLabel.setTextColor(Color.WHITE);
        speedMultLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        header.addView(speedMultLabel, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView minus = makeChip("-");
        setChipColor(minus, COLOR_BUTTON);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSpeedMult(speedMult - 1); }
        });
        LinearLayout.LayoutParams minusParams = new LinearLayout.LayoutParams(dp(40), dp(32));
        minusParams.rightMargin = dp(6);
        header.addView(minus, minusParams);

        TextView plus = makeChip("+");
        setChipColor(plus, COLOR_BUTTON);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setSpeedMult(speedMult + 1); }
        });
        header.addView(plus, new LinearLayout.LayoutParams(dp(40), dp(32)));
        addCurrentRow(header);
        registerSearchable(header, null, "unit speed movement speed multiplier");

        for (int start = SPEED_MULT_MIN; start <= SPEED_MULT_MAX; start += 4) {
            LinearLayout chips = new LinearLayout(activity);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            chips.setPadding(dp(4), dp(1), dp(4), dp(3));
            for (int n = start; n < start + 4 && n <= SPEED_MULT_MAX; n++) {
                final int value = n;
                TextView c = makeChip(n + "x");
                setChipColor(c, COLOR_ACTION);
                c.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { setSpeedMult(value); }
                });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(32), 1f);
                cp.rightMargin = dp(4);
                chips.addView(c, cp);
            }
            addCurrentRow(chips);
            registerSearchable(chips, null, "unit speed movement speed multiplier");
        }
    }

    private void setSpeedMult(int value) {
        speedMult = Math.max(SPEED_MULT_MIN, Math.min(SPEED_MULT_MAX, value));
        set(SET_SPEED_MULT, speedMult);
        updateSpeedMultLabel();
    }

    private void updateSpeedMultLabel() {
        if (speedMultLabel != null) {
            speedMultLabel.setText("UNIT SPEED  " + speedMult + "x");
        }
    }

    /** Two one-shot buttons: add Generals points, and jump to the highest rank. */
    private void addActionRow() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(2));

        TextView points = makeChip("+5 GENERAL PTS");
        setChipColor(points, COLOR_ACTION);
        points.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAction(ACT_ADD_GENERAL_POINTS, GENERAL_POINTS_PER_TAP); }
        });
        LinearLayout.LayoutParams pointsParams = new LinearLayout.LayoutParams(0, dp(36), 1f);
        pointsParams.rightMargin = dp(6);
        row.addView(points, pointsParams);

        TextView rank = makeChip("MAX RANK");
        setChipColor(rank, COLOR_ACTION);
        rank.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAction(ACT_MAX_RANK, 0); }
        });
        row.addView(rank, new LinearLayout.LayoutParams(0, dp(36), 1f));

        addCurrentRow(row);
        registerSearchable(points, null, "general points");
        registerSearchable(rank, null, "max rank");

        // Repair and capture share a two-column action row, matching the preview.
        LinearLayout repairCaptureRow = new LinearLayout(activity);
        repairCaptureRow.setOrientation(LinearLayout.HORIZONTAL);
        repairCaptureRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView repair = makeChip("REPAIR BUILDINGS");
        setChipColor(repair, COLOR_ACTION);
        repair.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAction(ACT_REPAIR_ALL_BUILDINGS, 0); }
        });
        LinearLayout.LayoutParams pairParams = new LinearLayout.LayoutParams(0, dp(36), 1f);
        pairParams.rightMargin = dp(6);
        repairCaptureRow.addView(repair, pairParams);
        TextView instantCapture = makeChip("INSTANT CAPTURE");
        setChipColor(instantCapture, COLOR_ACTION);
        instantCapture.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAction(ACT_INSTANT_CAPTURE, 0); }
        });
        repairCaptureRow.addView(instantCapture, new LinearLayout.LayoutParams(0, dp(36), 1f));
        addCurrentRow(repairCaptureRow);
        registerSearchable(repair, null, "repair buildings");
        registerSearchable(instantCapture, null, "instant capture");

        LinearLayout healRepairRow = new LinearLayout(activity);
        healRepairRow.setOrientation(LinearLayout.HORIZONTAL);
        healRepairRow.setPadding(0, dp(2), 0, dp(2));
        TextView healRepair = makeChip("HEAL / REPAIR ALL");
        setChipColor(healRepair, COLOR_ACTION);
        healRepair.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAction(ACT_HEAL_REPAIR_ALL, 0); }
        });
        healRepairRow.addView(healRepair, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));
        addCurrentRow(healRepairRow);
        registerSearchable(healRepairRow, null, "heal repair all units buildings");
    }

    /** A one-shot action; the engine applies it on its own thread. Tells the player if it could not run. */
    private void runAction(int id, int value) {
        boolean available = query(QUERY_AVAILABLE) != 0;
        if (nativeMissing || !available) {
            Toast.makeText(activity, R.string.cheat_status_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        set(id, value);
        Toast.makeText(activity, R.string.cheat_action_sent, Toast.LENGTH_SHORT).show();
    }

    private void changeEnergy(int delta) {
        energyBonus = Math.max(0, Math.min(ENERGY_MAX, energyBonus + delta));
        set(SET_ENERGY_BONUS, energyBonus);
        updateEnergyLabel();
    }

    private void updateEnergyLabel() {
        if (energyLabel != null) {
            energyLabel.setText(activity.getString(R.string.cheat_energy_bonus, energyBonus));
        }
        for (int i = 0; i < energyQuickChips.size(); i++) {
            int amount = new int[] { 0, 500, 1000, 2000 }[i];
            setChipColor(energyQuickChips.get(i), energyBonus == amount ? COLOR_ON : COLOR_BUTTON);
        }
    }

    private TextView makeChip(String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setPadding(dp(5), dp(1), dp(5), dp(1));
        t.setClickable(true);
        t.setFocusable(true);
        setChipColor(t, COLOR_BUTTON);
        t.setElevation(dp(1));
        return t;
    }

    private void setChipColor(TextView t, int color) {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { lighten(color, 0.12f), darken(color, 0.08f) });
        int stroke = color == COLOR_ON ? 0xFF59F0B1
            : (color == COLOR_OFF ? 0xFF71889E
            : (color == COLOR_ACTION ? 0xFF45DFF4 : 0xFF3C7A97));
        g.setStroke(dp(1), stroke);
        g.setCornerRadius(dp(9));
        t.setBackground(g);
    }

    private int lighten(int color, float amount) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        return Color.rgb(
            Math.min(255, (int) (r + (255 - r) * amount)),
            Math.min(255, (int) (g + (255 - g) * amount)),
            Math.min(255, (int) (b + (255 - b) * amount)));
    }

    private int darken(int color, float amount) {
        return Color.rgb(
            Math.max(0, (int) (Color.red(color) * (1f - amount))),
            Math.max(0, (int) (Color.green(color) * (1f - amount))),
            Math.max(0, (int) (Color.blue(color) * (1f - amount))));
    }

    // A short tap opens/closes the panel; dragging moves the button out of the way.
    private void installDragAndTap(final View button) {
        button.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY, startLeft, startTop;
            private boolean dragged;
            @Override public boolean onTouch(View v, MotionEvent e) {
                RelativeLayout.LayoutParams lp = (RelativeLayout.LayoutParams) v.getLayoutParams();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY();
                        startLeft = lp.leftMargin; startTop = lp.topMargin;
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) dragged = true;
                        if (dragged) {
                            int maxLeft = Math.max(0, parent.getWidth() - v.getWidth());
                            int maxTop = Math.max(0, parent.getHeight() - v.getHeight());
                            lp.leftMargin = Math.max(0, Math.min(maxLeft, (int) (startLeft + dx)));
                            lp.topMargin = Math.max(0, Math.min(maxTop, (int) (startTop + dy)));
                            v.setLayoutParams(lp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            togglePanel();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void togglePanel() {
        if (isPanelShown()) {
            closePanel();
        } else {
            panelRoot.setVisibility(View.VISIBLE);
            if (toggleButton != null) toggleButton.setVisibility(View.GONE);
            if (scrimView != null) scrimView.setVisibility(View.VISIBLE);
            HotkeyOverlayView.setCheatMenuOpen(true);
            refresh();
            applySearchFilter(searchInput == null ? "" : searchInput.getText().toString());
            if (rgbMode && npcStop != null && !npcStop.isOn()) {
                handler.removeCallbacks(rgbAnimation);
                handler.postDelayed(rgbAnimation, 90);
            }
        }
    }

    /** Reads the engine's current state into the controls (and tells if a game is running). */
    private void refresh() {
        int available = query(QUERY_AVAILABLE);
        toggleButton.setAlpha(nativeMissing ? 0.45f : (available != 0 ? 0.95f : 0.6f));
        if (!isPanelShown()) {
            return;
        }
        if (nativeMissing) {
            statusText.setText(R.string.cheat_status_no_native);
            statusText.setTextColor(0xFFEF5350);
            if (activeCountText != null) {
                activeCountText.setText("JNI ERROR");
                activeCountText.setTextColor(0xFFFFCDD5);
            }
            if (activeCountPill != null) {
                GradientDrawable errorPill = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] { 0xD47F1D1D, 0xC2450A0A });
                errorPill.setCornerRadius(dp(9));
                errorPill.setStroke(dp(1), 0xCCFB7185);
                activeCountPill.setBackground(errorPill);
            }
            if (searchInput != null) {
                searchInput.setHint("ERROR: Cheat functions are not linked in this engine");
            }
            return;
        }
        statusText.setText(available != 0 ? R.string.cheat_status_ready : R.string.cheat_status_unavailable);
        statusText.setTextColor(available != 0 ? 0xFF7FD99A : 0xFFFFB74D);
        int flags = query(QUERY_FLAGS);
        energyBonus = query(QUERY_ENERGY_BONUS);
        speedMult = Math.max(SPEED_MULT_MIN, Math.min(SPEED_MULT_MAX, query(QUERY_SPEED_MULT)));
        energyBonusStepper.setValue(energyBonus, false);
        unitSpeedStepper.setValue(speedMult, false);
        maxMoney.setOn((flags & 1) != 0);
        freezeMoney.setOn((flags & 2) != 0);
        fastBuild.setOn((flags & 4) != 0);
        energyFull.setOn((flags & 8) != 0);
        noCooldown.setOn((flags & 16) != 0);
        revealMap.setOn((flags & 32) != 0);
        healthBars.setOn((flags & 64) != 0);
        damage.setOn((flags & 256) != 0);
        fireRate.setOn((flags & 512) != 0);
        tough.setOn((flags & 1024) != 0);
        speed.setOn((flags & 2048) != 0);
        elite.setOn((flags & 4096) != 0);
        airAmmo.setOn((flags & 8192) != 0);
        buildAnywhere.setOn((flags & 16384) != 0);
        npcStop.setOn((flags & 32768) != 0);
        autoHealUnits.setOn((flags & 65536) != 0);
        autoRepairAll.setOn((flags & 131072) != 0);
        turretRangeSlider.setValue(query(QUERY_TURRET_RANGE_MULT), false);
        turretDamageSlider.setValue(query(QUERY_TURRET_DAMAGE_MULT), false);
        turretFireSpeedSlider.setValue(query(QUERY_TURRET_FIRE_SPEED_MULT), false);
        turretDetection.setOn((flags & 1048576) != 0);
        turretAccuracy.setOn((flags & 2097152) != 0);
        buildAnywhereExt.setOn((flags & 4194304) != 0);
        stealthDetection.setOn((flags & 8388608) != 0);
        updateEnergyLabel();
        updateSpeedMultLabel();
        updateActiveCount();
        updateQuickToggleStates();
        updatePanelTheme();
        if (searchInput != null) applySearchFilter(searchInput.getText().toString());
    }

    private void updateAppearanceControls() {
        if (rgbButton != null) {
            rgbButton.setText("RGB");
            setChipColor(rgbButton, rgbMode ? COLOR_ACTION : COLOR_BUTTON);
        }
        for (int i = 0; i < opacityChips.size(); i++) {
            setChipColor(opacityChips.get(i),
                Math.abs(panelOpacity - opacityValues.get(i)) < 0.01f ? COLOR_ACTION : COLOR_BUTTON);
        }
    }

    private void updatePanelTheme() {
        if (panel == null || npcStop == null) return;
        boolean powerMode = npcStop.isOn();
        int alphaTop = Math.round(panelOpacity * 255f);
        int alphaBottom = Math.round(Math.min(1f, panelOpacity + 0.08f) * 255f);
        int[] colors;
        if (powerMode) {
            colors = new int[] {
                Color.argb(Math.round(Math.min(1f, panelOpacity + 0.08f) * 255f), 46, 8, 16),
                Color.argb(Math.round(Math.min(1f, panelOpacity + 0.10f) * 255f), 24, 5, 10),
                Color.argb(Math.round(Math.min(1f, panelOpacity + 0.12f) * 255f), 12, 3, 6)
            };
        } else {
            colors = new int[] {
                Color.argb(alphaTop, 14, 29, 46),
                Color.argb(alphaBottom, 7, 15, 26)
            };
        }
        float pulse = (float) ((Math.sin((System.currentTimeMillis() % 2400L)
            * (Math.PI * 2.0 / 2400.0)) + 1.0) * 0.5);
        int borderColor = powerMode
            ? Color.rgb(Math.round(220 + 35 * pulse), Math.round(38 + 54 * pulse), Math.round(38 + 74 * pulse))
            : COLOR_CYAN;
        if (rgbMode && !powerMode) {
            float hue = (float) ((System.currentTimeMillis() / 35L) % 360L);
            borderColor = Color.HSVToColor(new float[] { hue, 0.78f, 1.0f });
        }
        if (activeCountPill != null) {
            GradientDrawable pillBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                powerMode
                    ? new int[] { 0xC47F1D1D, 0xB4450A0A }
                    : new int[] { 0xA60A2C3E, 0x9920182A });
            pillBg.setCornerRadius(dp(9));
            pillBg.setStroke(dp(1), borderColor);
            activeCountPill.setBackground(pillBg);
            activeCountText.setTextColor(powerMode ? 0xFFFEE2E2 : 0xFFBDF4FF);
            if (activeCountDot != null) {
                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(powerMode ? 0xFFFF3B5C : 0xFF34D399);
                dot.setSize(dp(6), dp(6));
                activeCountDot.setBackground(dot);
            }
        }
        GradientDrawable card = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        card.setStroke(dp(1), borderColor);
        card.setCornerRadius(dp(18));
        panel.setBackground(card);

        if (accentBar != null) {
            int accentA = powerMode ? 0xFF450A0A : (rgbMode
                ? Color.HSVToColor(new float[] { (float) ((System.currentTimeMillis() / 35L) % 360L), 0.8f, 1.0f })
                : COLOR_CYAN);
            int accentB = powerMode
                ? Color.rgb(Math.round(220 + 35 * pulse), Math.round(38 + 54 * pulse), Math.round(38 + 74 * pulse))
                : (rgbMode
                    ? Color.HSVToColor(new float[] { (float) (((System.currentTimeMillis() / 35L) + 115L) % 360L), 0.75f, 1.0f })
                    : 0xFF31D59B);
            GradientDrawable bar = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                powerMode
                    ? new int[] { 0xFF450A0A, accentB, 0xFFFF4D6D, 0xFFF97316, accentB, 0xFF450A0A }
                    : new int[] { accentA, accentB, 0x0031D59B });
            bar.setCornerRadius(dp(2));
            accentBar.setBackground(bar);
        }
        if (powerModeBadge != null) powerModeBadge.setVisibility(powerMode ? View.VISIBLE : View.GONE);
        if (brandMark != null) {
            GradientDrawable brandBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                powerMode
                    ? new int[] { 0x99DC2626, 0xB87F1D1D }
                    : new int[] { 0x3822D3EE, 0x2634D399 });
            brandBg.setCornerRadius(dp(10));
            brandBg.setStroke(dp(1), powerMode ? 0xD8F87171 : 0x8C22D3EE);
            brandMark.setBackground(brandBg);
            brandMark.setTextColor(powerMode ? 0xFFFFF1F2 : 0xFFBDF4FF);
        }
        int powerState = powerMode ? 1 : 0;
        if (lastThemePowerMode != powerState) {
            lastThemePowerMode = powerState;
            if (npcQuickButton != null) {
                npcQuickButton.setText("⚡  NPC STOP (ALLY + ENEMY)");
                npcQuickButton.setTextColor(powerMode ? 0xFFFFCDD5 : 0xFFE6F3FC);
            }
            if (npcQuickState != null) {
                npcQuickState.setText(powerMode ? "POWER ON" : "OFF");
                setChipColor(npcQuickState, powerMode ? COLOR_POWER_RED : COLOR_BUTTON);
            }
            if (npcQuickContainer != null) {
                GradientDrawable npcBg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    powerMode
                        ? new int[] { 0xB84A1723, 0xA0180B16 }
                        : new int[] { 0xB61A2635, 0x8C111A27 });
                npcBg.setCornerRadius(dp(10));
                npcBg.setStroke(dp(1), powerMode ? 0xB8FB7185 : 0x557C3E50);
                npcQuickContainer.setBackground(npcBg);
            }
            for (ToggleRow row : toggleRows) row.applyMode(powerMode);
            if (energyBonusStepper != null) energyBonusStepper.setValue(energyBonusStepper.value, false);
            if (unitSpeedStepper != null) unitSpeedStepper.setValue(unitSpeedStepper.value, false);
            if (turretRangeSlider != null) turretRangeSlider.setValue(turretRangeSlider.value, false);
            if (turretDamageSlider != null) turretDamageSlider.setValue(turretDamageSlider.value, false);
            if (turretFireSpeedSlider != null) turretFireSpeedSlider.setValue(turretFireSpeedSlider.value, false);
            if (scrimView != null) {
                if (powerMode) {
                    GradientDrawable dimmer = new GradientDrawable();
                    dimmer.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                    dimmer.setColors(new int[] { 0x2E190408, 0x6B7D081C });
                    dimmer.setGradientRadius(dp(420));
                    scrimView.setBackground(dimmer);
                } else {
                    scrimView.setBackgroundColor(0x47040A12);
                }
            }
        }
        if (toggleButton != null) {
            int activeCount = 0;
            for (ToggleRow row : toggleRows) if (row.isOn()) activeCount++;
            int fabBorder;
            int[] fabColors;
            if (powerMode) {
                fabBorder = 0xE8000000
                    | Math.round(220 + 35 * pulse) << 16
                    | Math.round(38 + 54 * pulse) << 8
                    | Math.round(38 + 74 * pulse);
            } else {
                fabBorder = rgbMode
                    ? Color.HSVToColor(new float[] { (float) ((System.currentTimeMillis() / 35L) % 360L), 0.72f, 1f })
                    : (activeCount > 0 ? 0xCC34D399 : 0x9C22D3EE);
            }
            fabColors = powerMode
                ? new int[] { 0xE67F1D1D, 0xE62D080C }
                : (activeCount > 0
                    ? new int[] { 0xD10B2C2A, 0xC20A2728 }
                    : new int[] { 0xD10A1826, 0xC20A1C2A });
            GradientDrawable fabBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, fabColors);
            fabBg.setCornerRadius(dp(24));
            fabBg.setStroke(dp(1), fabBorder);
            toggleButton.setBackground(fabBg);
            if (toggleDot != null) toggleDot.setTextColor(powerMode ? 0xFFFF3B5C : (activeCount > 0 ? 0xFF34D399 : COLOR_CYAN));
        }
        if (statusText != null) {
            statusText.setTextColor(powerMode ? 0xFFFF8796
                : (query(QUERY_AVAILABLE) != 0 ? 0xFF7FD99A : 0xFFFFB74D));
        }
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
            activity.getResources().getDisplayMetrics());
    }
}
