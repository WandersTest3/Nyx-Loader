package dev.nyx.installer.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import dev.nyx.installer.Api;
import dev.nyx.installer.R;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {

    private static final int PICK_FOLDER = 1;
    private static final int SAVE_FILE = 2;
    private static final int MAX_WIDTH = 480;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SharedPreferences preferences;

    private volatile List<Api.Version> versions = new ArrayList<>();
    private List<Target> targets = new ArrayList<>();
    private volatile String game;
    private volatile String version;
    private Target target;
    private boolean busy;
    private boolean working;
    private boolean failed;

    private TextView gameField;
    private TextView versionField;
    private TextView targetField;
    private CheckBox forge;
    private ProgressBar progress;
    private TextView status;
    private TextView install;
    private TextView open;
    private TextView folder;
    private TextView update;
    private boolean updating;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("installer", MODE_PRIVATE);
        targets = Target.available(this);
        game = preferences.getString("game", null);
        version = state == null ? null : state.getString("version");
        target = targets.get(0);
        String saved = preferences.getString("target", null);
        for (Target option : targets) {
            if (option.name().equals(saved)) {
                target = option;
            }
        }
        setContentView(build());
        refresh();
        load();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("version", version);
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private View build() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20), dp(20), dp(20), dp(20));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.nyx);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(logo, new LinearLayout.LayoutParams(dp(60), dp(60)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(14), 0, 0, 0);
        TextView title = text(26, R.color.text);
        title.setText(R.string.title);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView subtitle = text(14, R.color.muted);
        subtitle.setText(R.string.subtitle);
        names.addView(title);
        names.addView(subtitle);
        header.addView(names);
        column.addView(header);

        gameField = field(column, R.string.minecraft, 24);
        versionField = field(column, R.string.loader, 16);
        targetField = field(column, R.string.launcher, 16);
        gameField.setOnClickListener(view -> chooseGame());
        versionField.setOnClickListener(view -> chooseVersion());
        targetField.setOnClickListener(view -> chooseTarget());

        forge = new CheckBox(this);
        forge.setText(R.string.forge);
        forge.setTextSize(15);
        forge.setTextColor(getColor(R.color.text));
        forge.setMinHeight(dp(48));
        forge.setPadding(dp(8), 0, 0, 0);
        forge.setOnCheckedChangeListener((view, checked) -> {
            if (forge.isEnabled()) {
                Api.Version chosen = selected();
                if (chosen != null) {
                    preferences.edit().putBoolean(forgeKey(chosen), checked).apply();
                }
            }
        });
        column.addView(forge, params(12));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.INVISIBLE);
        column.addView(progress, params(4));
        status = text(15, R.color.muted);
        status.setMinLines(2);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(status, params(4));

        install = button(true);
        install.setOnClickListener(view -> start());
        column.addView(install, params(16));
        update = button(false);
        update.setText(R.string.update);
        update.setOnClickListener(view -> startUpdate());
        column.addView(update, params(10));
        open = button(false);
        open.setVisibility(View.GONE);
        column.addView(open, params(10));
        folder = button(false);
        folder.setText(R.string.change_folder);
        folder.setOnClickListener(view -> explainFolder());
        column.addView(folder, params(10));

        FrameLayout center = new FrameLayout(this);
        int width = Math.min(getResources().getDisplayMetrics().widthPixels, dp(MAX_WIDTH));
        center.addView(column, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(center);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        return scroll;
    }

    private LinearLayout.LayoutParams params(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        return params;
    }

    private TextView text(int size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        return view;
    }

    private Drawable box(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(getColor(fill));
        shape.setStroke(dp(1), getColor(stroke));
        shape.setCornerRadius(dp(8));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, null);
    }

    private TextView field(LinearLayout column, int label, int top) {
        TextView caption = text(14, R.color.muted);
        caption.setText(label);
        column.addView(caption, params(top));
        TextView value = text(16, R.color.text);
        value.setGravity(Gravity.CENTER_VERTICAL);
        value.setMinHeight(dp(52));
        value.setPadding(dp(14), dp(8), dp(14), dp(8));
        value.setBackground(box(R.color.field, R.color.line));
        value.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.arrow, 0);
        value.setTag(label);
        value.setClickable(true);
        value.setFocusable(true);
        column.addView(value, params(6));
        return value;
    }

    private TextView button(boolean primary) {
        TextView view = text(16, R.color.text);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(52));
        view.setPadding(dp(14), dp(8), dp(14), dp(8));
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setBackground(primary ? box(R.color.purple, R.color.purple_light) : box(R.color.field, R.color.line));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private void set(TextView field, String value) {
        field.setText(value);
        field.setContentDescription(getString((Integer) field.getTag()) + ": " + value);
    }

    private Api.Version selected() {
        for (Api.Version option : versions) {
            if (option.game.equals(game) && option.version.equals(version)) {
                return option;
            }
        }
        return null;
    }

    private String versionLabel(Api.Version option) {
        for (Api.Version first : versions) {
            if (first.game.equals(option.game)) {
                return first == option ? getString(R.string.latest, option.version) : option.version;
            }
        }
        return option.version;
    }

    private void refresh() {
        Api.Version chosen = selected();
        set(gameField, game == null || versions.isEmpty() ? "…" : game);
        set(versionField, chosen == null ? "…" : versionLabel(chosen));
        set(targetField, getString(target.name));
        boolean both = chosen != null && chosen.forge != null && chosen.fabric != null;
        forge.setEnabled(false);
        if (chosen != null) {
            forge.setChecked(includeForge(chosen));
            forge.setText(chosen.forgeVersion == null ? getString(R.string.forge)
                    : getString(!chosen.forgeAuto ? R.string.forge_install
                            : chosen.forgeFabric ? R.string.forge_auto : R.string.forge_only, chosen.forgeVersion));
        }
        forge.setEnabled(both && !busy);
        boolean enabled = !busy;
        for (View view : new View[] {gameField, versionField, targetField, install, update, folder}) {
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1.0F : 0.6F);
        }
        progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        install.setText(failed ? R.string.retry : R.string.install);
        update.setVisibility(target == Target.JSON ? View.GONE : View.VISIBLE);
        folder.setVisibility(target != Target.JSON && permission() != null ? View.VISIBLE : View.GONE);
    }

    private static String forgeKey(Api.Version option) {
        return option.forgeVersion == null ? "forge" : "forge13";
    }

    private boolean includeForge(Api.Version option) {
        return option.forge != null && (option.fabric == null
                || preferences.getBoolean(forgeKey(option), option.forgeVersion == null || option.forgeFabric));
    }

    private String forgeNote() {
        Api.Version chosen = selected();
        return chosen == null || chosen.forgeVersion == null || !includeForge(chosen) ? ""
                : "\n" + getString(chosen.forgeAuto ? R.string.forge_first : R.string.forge_note, chosen.forgeVersion);
    }

    private void message(String value, int color) {
        status.setText(value);
        status.setTextColor(getColor(color));
    }

    private void idle() {
        open.setVisibility(View.GONE);
        if (!versions.isEmpty()) {
            message(getString(R.string.ready), R.color.muted);
        }
        refresh();
    }

    private void load() {
        busy = true;
        failed = false;
        message(getString(R.string.loading), R.color.muted);
        refresh();
        worker.execute(() -> {
            try {
                List<Api.Version> loaded = Api.versions();
                runOnUiThread(() -> loaded(loaded));
            } catch (Exception error) {
                runOnUiThread(() -> {
                    busy = false;
                    failed = true;
                    message(getString(R.string.error_index, detail(error)), R.color.bad);
                    refresh();
                });
            }
        });
    }

    private void loaded(List<Api.Version> loaded) {
        busy = working;
        versions = loaded;
        boolean known = false;
        for (Api.Version option : versions) {
            known |= option.game.equals(game);
        }
        if (!known) {
            game = versions.get(0).game;
        }
        if (selected() == null) {
            newest();
        }
        if (working) {
            refresh();
        } else {
            idle();
        }
    }

    private void newest() {
        for (Api.Version option : versions) {
            if (option.game.equals(game)) {
                version = option.version;
                return;
            }
        }
    }

    private interface Choice {
        void pick(int index);
    }

    private void choose(int title, List<String> labels, int current, Choice choice) {
        new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(labels.toArray(new String[0]), current, (dialog, index) -> {
                    dialog.dismiss();
                    choice.pick(index);
                    idle();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void chooseGame() {
        List<String> games = new ArrayList<>();
        for (Api.Version option : versions) {
            if (!games.contains(option.game)) {
                games.add(option.game);
            }
        }
        if (!games.isEmpty()) {
            choose(R.string.minecraft, games, games.indexOf(game), index -> {
                game = games.get(index);
                preferences.edit().putString("game", game).apply();
                newest();
            });
        }
    }

    private void chooseVersion() {
        List<Api.Version> options = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Api.Version option : versions) {
            if (option.game.equals(game)) {
                options.add(option);
                labels.add(versionLabel(option));
            }
        }
        if (!options.isEmpty()) {
            choose(R.string.loader, labels, options.indexOf(selected()), index -> version = options.get(index).version);
        }
    }

    private void chooseTarget() {
        List<String> labels = new ArrayList<>();
        for (Target option : targets) {
            labels.add(getString(option.name));
        }
        choose(R.string.launcher, labels, targets.indexOf(target), index -> {
            target = targets.get(index);
            preferences.edit().putString("target", target.name()).apply();
        });
    }

    private Uri permission() {
        String saved = preferences.getString("folder." + target.name(), null);
        if (saved == null) {
            return null;
        }
        Uri uri = Uri.parse(saved);
        for (UriPermission granted : getContentResolver().getPersistedUriPermissions()) {
            if (granted.getUri().equals(uri) && granted.isWritePermission()) {
                return uri;
            }
        }
        return null;
    }

    private void start() {
        if (failed) {
            load();
            return;
        }
        if (busy || selected() == null) {
            return;
        }
        updating = false;
        open.setVisibility(View.GONE);
        if (target == Target.JSON) {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE, Setup.versionName(game) + ".json");
            launch(intent, SAVE_FILE);
            return;
        }
        Uri granted = permission();
        if (granted == null) {
            explainFolder();
        } else {
            install(granted);
        }
    }

    private void startUpdate() {
        if (failed) {
            load();
            return;
        }
        if (busy || versions.isEmpty()) {
            return;
        }
        updating = true;
        open.setVisibility(View.GONE);
        Uri granted = permission();
        if (granted == null) {
            explainFolder();
        } else {
            update(granted);
        }
    }

    private void update(Uri uri) {
        List<Api.Version> catalog = versions;
        Setup.Report[] report = new Setup.Report[1];
        run(() -> {
            runOnUiThread(() -> message(getString(R.string.step_update), R.color.muted));
            report[0] = Setup.update(new Tree(getContentResolver(), uri), catalog);
        }, () -> {
            List<String> lines = new ArrayList<>();
            if (!report[0].updated.isEmpty()) {
                lines.add(getString(R.string.updated, String.join("\n", report[0].updated)));
            }
            if (!report[0].current.isEmpty()) {
                lines.add(getString(R.string.up_to_date, String.join("\n", report[0].current)));
            }
            if (!report[0].failed.isEmpty()) {
                lines.add(getString(R.string.update_failed, String.join("\n", report[0].failed)));
            }
            if (lines.isEmpty()) {
                lines.add(getString(R.string.none_installed));
            }
            message(String.join("\n\n", lines), report[0].failed.isEmpty() ? R.color.good : R.color.bad);
        });
    }

    private void explainFolder() {
        String text = target == Target.OTHER ? getString(R.string.folder_other)
                : target == Target.FCL_SHARED ? getString(R.string.folder_fcl)
                : getString(target.opensDirectly() ? R.string.folder_app : R.string.folder_menu, target.label(this));
        new AlertDialog.Builder(this).setTitle(R.string.folder_title).setMessage(text)
                .setPositiveButton(R.string.continue_button, (dialog, which) -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, target.startFolder());
                    launch(intent, PICK_FOLDER);
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void launch(Intent intent, int code) {
        try {
            startActivityForResult(intent, code);
        } catch (ActivityNotFoundException missing) {
            message(getString(R.string.error_picker), R.color.bad);
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (code == PICK_FOLDER) {
            if (target.authority() != null && !target.authority().equals(uri.getAuthority())) {
                message(getString(R.string.error_wrong, target.label(this)), R.color.bad);
                return;
            }
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            preferences.edit().putString("folder." + target.name(), uri.toString()).apply();
            if (updating) {
                update(uri);
            } else {
                install(uri);
            }
        } else if (code == SAVE_FILE) {
            run(() -> Tree.write(getContentResolver(), uri, download()), () -> {
                message(getString(R.string.done_json, Setup.versionName(game)) + forgeNote(), R.color.good);
            });
        }
    }

    private interface Work {
        void run() throws Exception;
    }

    private void run(Work work, Runnable success) {
        busy = true;
        working = true;
        message(getString(R.string.step_version), R.color.muted);
        refresh();
        worker.execute(() -> {
            Exception problem = null;
            try {
                work.run();
            } catch (Exception error) {
                problem = error;
            }
            final Exception error = problem;
            runOnUiThread(() -> {
                busy = false;
                working = false;
                if (error == null) {
                    success.run();
                } else if (error instanceof Setup.MissingFolder) {
                    preferences.edit().remove("folder." + target.name()).apply();
                    message(getString(R.string.error_folder), R.color.bad);
                } else {
                    message(getString(R.string.error_install, detail(error)), R.color.bad);
                }
                refresh();
            });
        });
    }

    private byte[] download() throws IOException {
        for (int i = 0; selected() == null && i < 300; i++) {
            try {
                Thread.sleep(100L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        Api.Version chosen = selected();
        if (chosen == null) {
            throw new IOException(getString(R.string.error_variant));
        }
        String url = includeForge(chosen) ? chosen.forge : chosen.fabric;
        if (url == null) {
            throw new IOException(getString(R.string.error_variant));
        }
        return Api.download(url, Setup.versionName(chosen.game));
    }

    private void install(Uri uri) {
        final Target chosen = target;
        run(() -> {
            byte[] json = download();
            runOnUiThread(() -> message(getString(R.string.step_files), R.color.muted));
            Setup.install(new Tree(getContentResolver(), uri), chosen, game, json, icon());
        }, () -> {
            String name = Setup.versionName(game);
            int text = chosen.family == Target.Family.FCL ? R.string.done_fcl
                    : chosen.family == Target.Family.PROFILES ? R.string.done_profile : R.string.done_version;
            message(getString(text, name) + "\n" + getString(R.string.mods_hint, name) + forgeNote(), R.color.good);
            Intent launcher = chosen.packageName == null ? null
                    : getPackageManager().getLaunchIntentForPackage(chosen.packageName);
            if (launcher != null) {
                open.setText(getString(R.string.open_launcher, chosen.label(this)));
                open.setOnClickListener(view -> startActivity(launcher));
                open.setVisibility(View.VISIBLE);
            }
        });
    }

    private byte[] icon() throws IOException {
        try (InputStream input = getResources().openRawResource(R.raw.profile_icon)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private String detail(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getMessage() != null
                && cause.getMessage().equals(String.valueOf(cause.getCause()))) {
            cause = cause.getCause();
        }
        String text = cause.getMessage();
        return text == null || text.isEmpty() ? cause.getClass().getSimpleName() : text;
    }
}
