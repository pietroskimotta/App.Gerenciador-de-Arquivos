package br.com.pasta.arquivos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.Collator;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class MainActivity extends Activity {
    private static final int PICK_FOLDER = 41;
    private static final String THEME_PREFERENCE = "appearanceTheme";
    private static final String RECENT_ACCENTS = "recentAccentColors";
    private static final String RECENT_ACCENT_UNDO = "recentAccentUndo";
    private static final String RECENT_ACCENT_REDO = "recentAccentRedo";
    private static final int RECENT_ACCENT_LIMIT = 8;
    private static final String LIGHT_ACCENT_PREFERENCE = "lightAccentPalette";
    private static final String DARK_ACCENT_PREFERENCE = "darkAccentPalette";
    private static final String GROUP_FAVORITES = "groupFavoritesByStorage";
    private static final String SHOW_SECTION_SIZES = "showFavoriteSectionSizes";
    private static final String SHOW_SECTION_FILE_COUNTS = "showFavoriteSectionFileCounts";
    private static final String SHOW_SECTION_SUBFOLDER_COUNTS = "showFavoriteSectionSubfolderCounts";
    private static final String SHOW_SECTION_LAST_MODIFIED = "showFavoriteSectionLastModified";
    private static final String SHOW_SECTION_OLDEST_MODIFIED = "showFavoriteSectionOldestModified";
    private static final String SHOW_SECTION_LATEST_CREATION = "showFavoriteSectionLatestCreation";
    private static final int GRANTS = Intent.FLAG_GRANT_READ_URI_PERMISSION
        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static final Locale PORTUGUESE = new Locale("pt", "BR");
    private static final String[] SORT_LABELS = {"Nome", "Mais recentes", "Maior tamanho"};

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ArrayList<Crumb> path = new ArrayList<>();
    private final LinkedHashMap<Uri, Favorite> favorites = new LinkedHashMap<>();
    private final ArrayList<Documents.Entry> visible = new ArrayList<>();
    private final LinkedHashSet<Uri> selected = new LinkedHashSet<>();
    private List<Documents.Entry> entries = new ArrayList<>();
    private Documents documents;
    private AlertDialog favoriteScanProgress;
    private final FavoriteSectionTotals favoriteSectionTotals = new FavoriteSectionTotals();
    private SharedPreferences preferences;
    private final ArrayDeque<RecentAccentRemoval> undoRemovals = new ArrayDeque<>();
    private final ArrayDeque<RecentAccentRemoval> redoRemovals = new ArrayDeque<>();
    private ThemeMode themeMode;
    private boolean darkTheme;
    private AppColors colors;
    private AccentChoice activeAccent;
    private Uri tree;
    private Transfer transfer;
    private BatchJob batch;
    private String query = "";
    private int sort;
    private int listingVersion;
    private boolean loading;
    private boolean loadFailed;
    private boolean working;
    private boolean closed;
    private boolean canCreate;
    private boolean writable;

    private LinearLayout screen;
    private LinearLayout transferBar;
    private LinearLayout folderOptions;
    private LinearLayout selectionOptions;
    private TextView selectionCount;
    private Button selectAll;
    private Button selectSearchResults;
    private Button selectResultsInSelection;
    private Button deselectResultsInSelection;
    private LinearLayout searchSelectionCommands;
    private Button invertSelection;
    private final Button[] selectionActions = new Button[BatchAction.values().length];
    private FrameLayout content;
    private ListView list;
    private FileAdapter adapter;
    private TextView count;
    private TextView currentTitle;
    private Button newFolder;
    private Button sortButton;
    private EditText search;
    private HorizontalScrollView breadcrumbScroll;
    private LinearLayout breadcrumbs;

    private enum ThemeMode {
        SYSTEM("Sistema"), LIGHT("Claro"), DARK("Escuro");

        final String label;

        ThemeMode(String label) {
            this.label = label;
        }

        static ThemeMode fromPreference(String value) {
            for (ThemeMode mode : values()) {
                if (mode.name().equals(value)) {
                    return mode;
                }
            }
            return SYSTEM;
        }

        boolean isDark(Configuration configuration) {
            return this == DARK || (this == SYSTEM
                && (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        }
    }

    private static final class AppColors {
        final int background;
        final int surface;
        final int text;
        final int secondaryText;
        final int accent;
        final int buttonAccent;
        final int onAccent;
        final int tint;
        final int imageTint;
        final int fileTint;

        AppColors(MainActivity activity, boolean dark, AccentChoice choice) {
            background = activity.getColor(dark ? R.color.dark_background : R.color.light_background);
            surface = dark ? activity.getColor(R.color.dark_surface) : Color.WHITE;
            text = dark ? 0xFFF3EFF9 : 0xFF221D3B;
            secondaryText = dark ? 0xFFBFB6D1 : 0xFF655F7A;
            buttonAccent = choice.color(activity, dark);
            accent = choice.isCustom() ? readableAccent(buttonAccent, background, surface, dark) : buttonAccent;
            onAccent = choice.isCustom() ? textOnColor(buttonAccent) : (dark ? 0xFF241843 : Color.WHITE);
            tint = choice.isDefault() ? (dark ? 0xFF322746 : 0xFFEAE4FF) : blend(background, accent, 0.14f);
            imageTint = dark ? 0xFF223A34 : 0xFFE3F3EE;
            fileTint = dark ? 0xFF2A2D44 : 0xFFEDF0FA;
        }
    }

    private static final class Crumb {
        final Uri uri;
        String name;

        Crumb(Uri uri, String name) {
            this.uri = uri;
            this.name = name;
        }
    }

    private enum FavoriteSort {
        NAME_ASC("Ordenar de A a Z", "Favoritos ordenados de A a Z."),
        NAME_DESC("Ordenar de Z a A", "Favoritos ordenados de Z a A."),
        RECENT("Mais recentes primeiro", "Favoritos ordenados do mais recente ao mais antigo."),
        OLDEST("Mais antigos primeiro", "Favoritos ordenados do mais antigo ao mais recente."),
        LAST_ACCESS_RECENT("Último acesso mais recente", "Favoritos ordenados pelo último acesso."),
        LAST_ACCESS_OLDEST("Último acesso mais antigo", "Favoritos ordenados do último acesso mais antigo ao mais recente."),
        MOST_ACCESSED("Mais acessadas primeiro", "Favoritos ordenados pela frequência de acesso."),
        LEAST_ACCESSED("Menos acessadas primeiro", "Favoritos ordenados das menos acessadas às mais acessadas."),
        LARGEST("Maiores primeiro", "Favoritos ordenados por tamanho."),
        SMALLEST("Menores primeiro", "Favoritos ordenados das menores às maiores."),
        MOST_FILES("Mais arquivos primeiro", "Favoritos ordenados pela quantidade de arquivos."),
        FEWEST_FILES("Menos arquivos primeiro", "Favoritos ordenados das pastas com menos arquivos às com mais."),
        MOST_SUBFOLDERS("Mais subpastas primeiro", "Favoritos ordenados pela quantidade de subpastas."),
        FEWEST_SUBFOLDERS("Menos subpastas primeiro", "Favoritos ordenados das pastas com menos subpastas às com mais."),
        MODIFIED_RECENT("Modificadas mais recentemente", "Favoritos ordenados pela data da última modificação."),
        MODIFIED_OLDEST("Modificadas há mais tempo", "Favoritos ordenados da modificação mais antiga à mais recente."),
        CREATED_RECENT("Criadas mais recentemente", "Favoritos ordenados pela data de criação registrada."),
        CREATED_OLDEST("Criadas há mais tempo", "Favoritos ordenados da criação mais antiga à mais recente."),
        PATH_ASC("Caminho completo de A a Z", "Favoritos ordenados pelo caminho completo de A a Z."),
        PATH_DESC("Caminho completo de Z a A", "Favoritos ordenados pelo caminho completo de Z a A."),
        DEPTH_ASC("Menos profundas primeiro", "Favoritos ordenados das pastas menos profundas às mais profundas."),
        DEPTH_DESC("Mais profundas primeiro", "Favoritos ordenados das pastas mais profundas às menos profundas."),
        PARENT_ASC("Pasta pai de A a Z", "Favoritos ordenados pelo nome da pasta pai de A a Z."),
        PARENT_DESC("Pasta pai de Z a A", "Favoritos ordenados pelo nome da pasta pai de Z a A."),
        ROOT_ASC("Pasta raiz de A a Z", "Favoritos ordenados pelo nome da pasta raiz de A a Z."),
        ROOT_DESC("Pasta raiz de Z a A", "Favoritos ordenados pelo nome da pasta raiz de Z a A."),
        PROVIDER_ASC("Provedor de armazenamento de A a Z", "Favoritos ordenados pelo nome do provedor de A a Z."),
        PROVIDER_DESC("Provedor de armazenamento de Z a A", "Favoritos ordenados pelo nome do provedor de Z a A."),
        VOLUME_ASC("Volume de armazenamento de A a Z", "Favoritos ordenados pelo nome do volume de A a Z."),
        VOLUME_DESC("Volume de armazenamento de Z a A", "Favoritos ordenados pelo nome do volume de Z a A."),
        INTERNAL_FIRST("Armazenamento interno primeiro", "Favoritos do armazenamento interno no início."),
        INTERNAL_LAST("Armazenamento interno por último", "Favoritos do armazenamento interno no fim."),
        EXTERNAL_FIRST("Armazenamento externo primeiro", "Favoritos do armazenamento externo no início."),
        EXTERNAL_LAST("Armazenamento externo por último", "Favoritos do armazenamento externo no fim."),
        CLOUD_FIRST("Armazenamento em nuvem primeiro", "Favoritos do armazenamento em nuvem no início."),
        CLOUD_LAST("Armazenamento em nuvem por último", "Favoritos do armazenamento em nuvem no fim.");

        final String label;
        final String confirmation;

        FavoriteSort(String label, String confirmation) {
            this.label = label;
            this.confirmation = confirmation;
        }
    }

    private enum FavoriteStorage {
        INTERNAL("Armazenamento interno"),
        EXTERNAL("Armazenamento externo"),
        CLOUD("Armazenamento em nuvem"),
        OTHER("Outros armazenamentos");

        final String label;

        FavoriteStorage(String label) {
            this.label = label;
        }
    }

    private static final class Favorite {
        final Uri tree;
        final List<Crumb> path;
        final long addedAt;
        long lastAccessedAt;
        long accessCount;

        Favorite(Uri tree, List<Crumb> path, long addedAt, long lastAccessedAt, long accessCount) {
            this.tree = tree;
            this.path = copyPath(path);
            this.addedAt = addedAt;
            this.lastAccessedAt = lastAccessedAt;
            this.accessCount = accessCount;
        }

        Crumb folder() {
            return path.get(path.size() - 1);
        }

        String parentName() {
            return path.size() > 1 ? path.get(path.size() - 2).name : null;
        }

        String location() {
            return path.subList(0, path.size() - 1).stream().map(crumb -> crumb.name)
                .collect(Collectors.joining(" › "));
        }
    }

    private static List<Crumb> copyPath(List<Crumb> source) {
        List<Crumb> result = new ArrayList<>(source.size());
        for (Crumb crumb : source) {
            result.add(new Crumb(crumb.uri, crumb.name));
        }
        return result;
    }

    private static final class Transfer {
        final ArrayList<Uri> sources;
        final ArrayList<String> names;
        final Uri parent;
        final boolean move;

        Transfer(List<Documents.Entry> entries, Uri parent, boolean move) {
            this(new ArrayList<>(entries.size()), new ArrayList<>(entries.size()), parent, move);
            for (Documents.Entry entry : entries) {
                sources.add(entry.uri);
                names.add(entry.name);
            }
        }

        Transfer(ArrayList<Uri> sources, ArrayList<String> names, Uri parent, boolean move) {
            this.sources = sources;
            this.names = names;
            this.parent = parent;
            this.move = move;
        }
    }

    private enum BatchAction {
        COPY("Copiar", "copiados"),
        MOVE("Mover", "movidos"),
        DELETE("Excluir", "excluídos");

        final String label;
        final String completed;

        BatchAction(String label, String completed) {
            this.label = label;
            this.completed = completed;
        }

        boolean allows(Documents.Entry entry) {
            if (entry.folder()) {
                return false;
            }
            switch (this) {
                case COPY: return !entry.supports(Document.FLAG_VIRTUAL_DOCUMENT);
                case MOVE: return Documents.canMove(entry);
                case DELETE: return entry.supports(Document.FLAG_SUPPORTS_DELETE);
                default: throw new AssertionError(this);
            }
        }
    }

    private static final class BatchJob {
        final int total;
        final BatchAction action;
        Consumer<BatchJob> listener;
        ArrayList<String> failures;

        BatchJob(int total, BatchAction action) {
            this.total = total;
            this.action = action;
        }

        void finish(ArrayList<String> failures) {
            this.failures = failures;
            if (listener != null) {
                listener.accept(this);
            }
        }
    }

    @Override
    public void onCreate(Bundle state) {
        preferences = getSharedPreferences("pasta", MODE_PRIVATE);
        loadRecentAccentRemovals(undoRemovals, RECENT_ACCENT_UNDO, true);
        loadRecentAccentRemovals(redoRemovals, RECENT_ACCENT_REDO, false);
        themeMode = ThemeMode.fromPreference(preferences.getString(THEME_PREFERENCE, ThemeMode.SYSTEM.name()));
        darkTheme = themeMode.isDark(getResources().getConfiguration());
        setTheme(darkTheme ? R.style.AppThemeDark : R.style.AppThemeLight);
        activeAccent = preferredAccent(darkTheme);
        activeAccent.palette.apply(this, darkTheme);
        super.onCreate(state);
        colors = new AppColors(this, darkTheme, activeAccent);
        documents = new Documents(getContentResolver());
        batch = (BatchJob) getLastNonConfigurationInstance();
        working = batch != null;
        sort = preferences.getInt("sort", 0);
        loadFavorites();
        String savedTree = preferences.getString("folder", null);
        if (savedTree != null) {
            tree = Uri.parse(savedTree);
            writable = hasWriteGrant();
            path.add(new Crumb(DocumentsContract.buildDocumentUriUsingTree(
                tree, DocumentsContract.getTreeDocumentId(tree)), "Pasta autorizada"));
            if (state != null && savedTree.equals(state.getString("tree"))) {
                ArrayList<String> uris = state.getStringArrayList("path");
                ArrayList<String> names = state.getStringArrayList("names");
                if (uris != null && names != null && uris.size() == names.size()) {
                    for (int index = 1; index < uris.size(); index++) {
                        path.add(new Crumb(Uri.parse(uris.get(index)), names.get(index)));
                    }
                }
                query = state.getString("query", "");
                ArrayList<Uri> sources = state.getParcelableArrayList("transferSources");
                ArrayList<String> transferNames = state.getStringArrayList("transferNames");
                Uri parent = state.getParcelable("transferParent");
                if (sources != null && !sources.isEmpty() && transferNames != null
                        && sources.size() == transferNames.size() && parent != null && batch == null) {
                    transfer = new Transfer(sources, transferNames, parent, state.getBoolean("transferMove"));
                }
                ArrayList<Uri> selection = state.getParcelableArrayList("selected");
                if (selection != null && batch == null) {
                    selected.addAll(selection);
                }
            }
        }
        render();
        if (tree != null) {
            load();
        }
        if (batch != null) {
            batch.listener = this::finishBatch;
            if (batch.failures != null) {
                finishBatch(batch);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (tree == null) {
            return;
        }
        ArrayList<String> uris = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>();
        for (Crumb crumb : path) {
            uris.add(crumb.uri.toString());
            names.add(crumb.name);
        }
        state.putString("tree", tree.toString());
        state.putString("query", query);
        state.putStringArrayList("path", uris);
        state.putStringArrayList("names", names);
        if (transfer != null && !working) {
            state.putParcelableArrayList("transferSources", transfer.sources);
            state.putParcelable("transferParent", transfer.parent);
            state.putStringArrayList("transferNames", transfer.names);
            state.putBoolean("transferMove", transfer.move);
        }
        state.putParcelableArrayList("selected", new ArrayList<>(selected));
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        return batch;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tree != null && !loading && !working) {
            writable = hasWriteGrant();
            load();
        }
    }

    @Override
    protected void onDestroy() {
        closed = true;
        favoriteSectionTotals.clear();
        if (favoriteScanProgress != null) {
            favoriteScanProgress.dismiss();
        }
        if (batch != null) {
            batch.listener = null;
        }
        io.shutdown();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!selected.isEmpty()) {
            clearSelection();
        } else if (path.size() > 1) {
            goTo(path.size() - 2);
        } else {
            super.onBackPressed();
        }
    }

    private void render() {
        screen = column();
        screen.setBackgroundColor(colors.background);
        screen.setFocusableInTouchMode(true);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            screen.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
                WindowInsetsController controller = view.getWindowInsetsController();
                if (controller != null) {
                    int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controller.setSystemBarsAppearance(darkTheme ? 0 : lightBars, lightBars);
                }
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(screen);
        screen.requestFocus();

        LinearLayout toolbar = row();
        padding(toolbar, 18, 0, 8, 0);
        Glyph logo = new Glyph(this, "folder", Color.WHITE, getColor(R.color.light_accent), 12, 22);
        toolbar.addView(logo, dimensions(38, 38));
        TextView brand = label(getString(R.string.app_name), 20, colors.text, true);
        brand.setSingleLine(true);
        brand.setEllipsize(TextUtils.TruncateAt.END);
        padding(brand, 10, 0, 0, 0);
        toolbar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        toolbar.addView(button("Favoritos", false, this::showFavorites), dimensions(-2, 44));
        if (tree != null) {
            Glyph change = iconButton("connect", "Escolher outra pasta", this::chooseFolder);
            toolbar.addView(change, dimensions(48, 48));
        }
        Glyph appearance = iconButton("theme", getString(R.string.theme_title), this::chooseTheme);
        toolbar.addView(appearance, dimensions(48, 48));
        screen.addView(toolbar, dimensions(-1, 64));

        if (tree == null) {
            renderWelcome();
        } else {
            renderBrowser();
        }
    }

    private void chooseTheme() {
        if (working) {
            toast("Aguarde a operação em andamento.");
            return;
        }
        hideKeyboard();
        ThemeMode[] modes = ThemeMode.values();
        CharSequence[] labels = {ThemeMode.SYSTEM.label, ThemeMode.LIGHT.label, ThemeMode.DARK.label};
        dialogBuilder()
            .setTitle(R.string.theme_title)
            .setSingleChoiceItems(labels, themeMode.ordinal(), (dialog, which) -> {
                ThemeMode choice = modes[which];
                dialog.dismiss();
                if (choice != themeMode) {
                    themeMode = choice;
                    preferences.edit().putString(THEME_PREFERENCE, choice.name()).apply();
                    if (choice.isDark(getResources().getConfiguration()) != darkTheme) {
                        recreate();
                    }
                }
            })
            .setNeutralButton("Cor de destaque", (dialog, which) -> chooseAccentTheme())
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private static String accentPreferenceKey(boolean dark) {
        return dark ? DARK_ACCENT_PREFERENCE : LIGHT_ACCENT_PREFERENCE;
    }

    private AccentChoice preferredAccent(boolean dark) {
        return AccentChoice.fromPreference(preferences.getString(accentPreferenceKey(dark), null));
    }

    private void chooseAccentTheme() {
        String[] choices = {"Tema claro · " + preferredAccent(false).label(), "Tema escuro · " + preferredAccent(true).label()};
        dialogBuilder()
            .setTitle("Cor de destaque")
            .setItems(choices, (dialog, which) -> chooseAccent(which == 1))
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private void chooseAccent(boolean dark) {
        AccentChoice current = preferredAccent(dark);
        AccentPalette[] palettes = AccentPalette.values();
        String[] labels = new String[palettes.length + 1];
        labels[0] = "Seletor visual";
        for (int index = 0; index < palettes.length; index++) {
            labels[index + 1] = palettes[index].label;
        }
        ArrayAdapter<String> options = new ArrayAdapter<String>(this, android.R.layout.select_dialog_singlechoice,
                android.R.id.text1, labels) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, recycled, parent);
                int color = position == 0 ? current.color(MainActivity.this, dark)
                    : palettes[position - 1].color(MainActivity.this, dark);
                GradientDrawable swatch = shape(color, 12);
                swatch.setBounds(0, 0, dp(22), dp(22));
                row.setCompoundDrawablePadding(dp(12));
                row.setCompoundDrawablesRelative(null, null, swatch, null);
                return row;
            }
        };
        dialogBuilder()
            .setTitle(dark ? "Cor do tema escuro" : "Cor do tema claro")
            .setSingleChoiceItems(options, current.isCustom() ? 0 : current.palette.ordinal() + 1, (dialog, which) -> {
                dialog.dismiss();
                if (which == 0) {
                    chooseVisualAccent(dark, current);
                } else {
                    saveAccent(dark, palettes[which - 1].name());
                }
            })
            .setNeutralButton("Código HEX", (dialog, which) -> chooseHexAccent(dark, current))
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private void chooseVisualAccent(boolean dark, AccentChoice current) {
        AccentColorPicker picker = new AccentColorPicker(this, current.color(this, dark));
        LinearLayout panel = column();
        panel.addView(picker, dimensions(-1, -2));

        LinearLayout clipboardActions = row();
        padding(clipboardActions, 24, 0, 24, 8);
        clipboardActions.addView(button("Copiar HEX", false, () -> copyVisualAccent(picker.selectedColor())),
            new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams pasteSize = new LinearLayout.LayoutParams(0, -1, 1);
        pasteSize.setMarginStart(dp(8));
        clipboardActions.addView(button("Colar HEX", false, () -> pasteVisualAccent(picker)), pasteSize);
        panel.addView(clipboardActions, dimensions(-1, 56));
        addRecentAccentSection(panel, picker, dark);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel, dimensions(-1, -2));
        dialogBuilder()
            .setTitle(dark ? "Seletor visual do tema escuro" : "Seletor visual do tema claro")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar", (dialog, which) -> {
                if (picker.selectedColor() != current.color(this, dark)) {
                    saveAccent(dark, AccentChoice.formatHex(picker.selectedColor()));
                }
            })
            .show();
    }

    private record RecentAccentRemoval(Integer color, int position, String before, String after) {
        boolean clearsHistory() {
            return color == null;
        }

        String resultingHistory(boolean undoing) {
            return undoing ? before : after;
        }
    }

    private void addRecentAccentSection(LinearLayout panel, AccentColorPicker picker, boolean dark) {
        LinearLayout section = column();
        padding(section, 24, 8, 24, 12);
        LinearLayout header = row();
        header.addView(label("Cores recentes", 15, colors.text, true), new LinearLayout.LayoutParams(0, -2, 1));
        section.addView(header, dimensions(-1, -2));
        TextView empty = label("As cores salvas aparecerão aqui.", 13, colors.secondaryText, false);
        add(section, empty, -1, -2, 4);
        Set<Integer> recent = recentAccents(dark);
        if (!recent.isEmpty() || !undoRemovals.isEmpty() || !redoRemovals.isEmpty()) {
            LinearLayout historyActions = column();
            TextView historyStatus = label("", 13, colors.secondaryText, false);
            historyStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            historyStatus.setVisibility(View.GONE);
            historyActions.addView(historyStatus, dimensions(-1, -2));

            LinearLayout actionButtons = row();
            Button undo = button(getString(R.string.recent_accent_undo, 0), false, () -> {});
            Button redo = button(getString(R.string.recent_accent_redo, 0), false, () -> {});
            undo.setMinimumHeight(dp(48));
            redo.setMinimumHeight(dp(48));
            padding(undo, 12, 6, 12, 6);
            padding(redo, 12, 6, 12, 6);
            actionButtons.addView(undo, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams redoSize = new LinearLayout.LayoutParams(0, -2, 1);
            redoSize.setMarginStart(dp(8));
            actionButtons.addView(redo, redoSize);
            add(historyActions, actionButtons, -1, -2, 8);
            Button viewActions = button(getString(R.string.recent_accent_view_actions), false, () -> {});
            viewActions.setMinimumHeight(dp(48));
            add(historyActions, viewActions, -1, -2, 8);

            HorizontalScrollView scroll = new HorizontalScrollView(this);
            LinearLayout swatches = row();
            scroll.addView(swatches);
            add(section, historyActions, -1, -2, 8);
            add(section, scroll, -1, -2, 8);
            Button clear = button("Limpar histórico", false, () -> {});
            header.addView(clear, dimensions(-2, 48));
            Runnable updateHistoryVisibility = () -> {
                boolean hasColors = swatches.getChildCount() > 0;
                clear.setVisibility(hasColors ? View.VISIBLE : View.GONE);
                scroll.setVisibility(hasColors ? View.VISIBLE : View.GONE);
                empty.setVisibility(hasColors ? View.GONE : View.VISIBLE);
                updateRecentAccentAction(undo, R.string.recent_accent_undo, undoRemovals);
                updateRecentAccentAction(redo, R.string.recent_accent_redo, redoRemovals);
                historyActions.setVisibility(undo.isEnabled() || redo.isEnabled() ? View.VISIBLE : View.GONE);
            };
            Consumer<RecentAccentRemoval> applyRemoval = removal -> {
                undoRemovals.addLast(removal);
                saveRecentAccentHistory(preferences.edit(), removal.after());
                if (removal.clearsHistory()) {
                    swatches.removeAllViews();
                    historyStatus.setText("Histórico limpo.");
                } else {
                    swatches.removeViewAt(removal.position());
                    historyStatus.setText("Cor " + AccentChoice.formatHex(removal.color()) + " removida.");
                }
                historyStatus.setVisibility(View.VISIBLE);
                updateHistoryVisibility.run();
            };
            Consumer<Integer> removeColor = color -> {
                Set<Integer> previous = recentAccents(dark);
                int position = new ArrayList<>(previous).indexOf(color);
                Set<Integer> remaining = new LinkedHashSet<>(previous);
                remaining.remove(color);
                redoRemovals.clear();
                applyRemoval.accept(new RecentAccentRemoval(color, position,
                    serializeRecentAccents(previous), serializeRecentAccents(remaining)));
            };
            BiConsumer<Boolean, Integer> moveSteps = (undoing, count) -> {
                ArrayDeque<RecentAccentRemoval> source = undoing ? undoRemovals : redoRemovals;
                ArrayDeque<RecentAccentRemoval> destination = undoing ? redoRemovals : undoRemovals;
                if (count < 1 || count > source.size()) {
                    return;
                }
                for (int step = 0; step < count; step++) {
                    destination.addLast(source.removeLast());
                }
                RecentAccentRemoval last = destination.getLast();
                String history = last.resultingHistory(undoing);
                saveRecentAccentHistory(preferences.edit(), history);
                swatches.removeAllViews();
                for (int color : parseRecentAccents(history)) {
                    swatches.addView(recentAccentSwatch(picker, color, () -> removeColor.accept(color)));
                }
                if (count > 1) {
                    int summary = undoing ? R.string.recent_accent_undo_batch : R.string.recent_accent_redo_batch;
                    historyStatus.setText(getString(summary, count));
                } else if (last.clearsHistory()) {
                    historyStatus.setText(undoing ? "Histórico restaurado." : "Histórico limpo.");
                } else {
                    String hex = AccentChoice.formatHex(last.color());
                    historyStatus.setText("Cor " + hex + (undoing ? " restaurada." : " removida."));
                }
                historyStatus.setVisibility(View.VISIBLE);
                updateHistoryVisibility.run();
            };
            undo.setOnClickListener(view -> moveSteps.accept(true, 1));
            redo.setOnClickListener(view -> moveSteps.accept(false, 1));
            viewActions.setOnClickListener(view -> showRecentAccentActions(
                count -> moveSteps.accept(true, count), count -> moveSteps.accept(false, count)));
            clear.setOnClickListener(view -> dialogBuilder()
                .setTitle("Limpar histórico de cores?")
                .setMessage("Todas as cores recentes dos temas claro e escuro serão removidas.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Limpar", (dialog, which) -> {
                    String before = serializeRecentAccents(recentAccents(dark));
                    redoRemovals.clear();
                    applyRemoval.accept(new RecentAccentRemoval(null, -1, before, ""));
                })
                .show());

            for (int color : recent) {
                swatches.addView(recentAccentSwatch(picker, color, () -> removeColor.accept(color)));
            }
            updateHistoryVisibility.run();
        }
        panel.addView(section, dimensions(-1, -2));
    }

    private void updateRecentAccentAction(Button button, int label, ArrayDeque<RecentAccentRemoval> removals) {
        String title = getString(label, removals.size());
        RecentAccentRemoval next = removals.peekLast();
        if (next != null) {
            title += "\n" + recentAccentActionDescription(next);
        }
        button.setText(title);
        button.setEnabled(next != null);
        button.setAlpha(next != null ? 1f : 0.48f);
    }

    private String recentAccentActionDescription(RecentAccentRemoval removal) {
        return removal.clearsHistory() ? getString(R.string.recent_accent_clear_description)
            : getString(R.string.recent_accent_removal_description, AccentChoice.formatHex(removal.color()));
    }

    private void showRecentAccentActions(IntConsumer undoThrough, IntConsumer redoThrough) {
        LinearLayout actions = column();
        padding(actions, 24, 8, 24, 16);
        add(actions, label(getString(R.string.recent_accent_actions_hint), 13, colors.secondaryText, false), -1, -2, 6);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(actions, dimensions(-1, -2));
        AlertDialog dialog = dialogBuilder()
            .setTitle(R.string.recent_accent_actions_title)
            .setView(scroll)
            .setPositiveButton(R.string.recent_accent_actions_close, null)
            .create();
        addRecentAccentActionList(actions, R.string.recent_accent_undo, undoRemovals, count ->
            confirmRecentAccentBatch(dialog, undoRemovals, count, true, undoThrough));
        addRecentAccentActionList(actions, R.string.recent_accent_redo, redoRemovals, count ->
            confirmRecentAccentBatch(dialog, redoRemovals, count, false, redoThrough));
        dialog.show();
    }

    private void confirmRecentAccentBatch(AlertDialog actions, ArrayDeque<RecentAccentRemoval> removals,
                                          int count, boolean undoing, IntConsumer applyThrough) {
        Runnable applySelection = () -> {
            actions.dismiss();
            applyThrough.accept(count);
        };
        if (count == 1) {
            applySelection.run();
            return;
        }
        List<String> selectedSteps = new ArrayList<>(count);
        Iterator<RecentAccentRemoval> steps = removals.descendingIterator();
        RecentAccentRemoval last = null;
        for (int index = 1; index <= count; index++) {
            last = steps.next();
            selectedSteps.add(getString(R.string.recent_accent_confirmation_step, index, recentAccentActionDescription(last)));
        }
        int title = undoing ? R.string.recent_accent_confirm_undo : R.string.recent_accent_confirm_redo;
        int confirm = undoing ? R.string.recent_accent_do_undo : R.string.recent_accent_do_redo;
        Set<Integer> current = parseRecentAccents(removals.getLast().resultingHistory(!undoing));
        Set<Integer> result = parseRecentAccents(last.resultingHistory(undoing));
        dialogBuilder()
            .setTitle(getString(title, count))
            .setView(recentAccentConfirmationView(selectedSteps, current, result))
            .setNegativeButton(R.string.recent_accent_actions_cancel, null)
            .setPositiveButton(confirm, (dialog, which) -> applySelection.run())
            .show();
    }

    private View recentAccentConfirmationView(List<String> selectedSteps, Set<Integer> current, Set<Integer> result) {
        LinearLayout content = column();
        padding(content, 24, 8, 24, 12);
        add(content, label(String.join("\n", selectedSteps), 14, colors.text, false), -1, -2, 4);
        LinearLayout comparison = row();
        comparison.setGravity(Gravity.TOP);
        TextView currentCount = label(getString(R.string.recent_accent_current_count, current.size()),
            14, colors.text, true);
        comparison.addView(currentCount, new LinearLayout.LayoutParams(0, -2, 1));
        TextView resultCount = label(getString(R.string.recent_accent_final_count, result.size()),
            14, colors.text, true);
        LinearLayout.LayoutParams resultSize = new LinearLayout.LayoutParams(0, -2, 1);
        resultSize.setMarginStart(dp(8));
        comparison.addView(resultCount, resultSize);
        add(content, comparison, -1, -2, 16);
        int difference = result.size() - current.size();
        String change = getString(R.string.recent_accent_count_unchanged);
        if (difference != 0) {
            int quantity = Math.abs(difference);
            int message = difference > 0 ? R.plurals.recent_accent_count_gain : R.plurals.recent_accent_count_loss;
            change = getResources().getQuantityString(message, quantity, quantity);
        }
        add(content, label(change, 14, colors.text, true), -1, -2, 8);
        String percentChange = getString(R.string.recent_accent_percent_no_base);
        int percentColor = colors.secondaryText;
        if (!current.isEmpty()) {
            if (difference > 0) {
                percentColor = getColor(darkTheme ? R.color.recent_accent_gain_dark : R.color.recent_accent_gain_light);
            } else if (difference < 0) {
                percentColor = getColor(darkTheme ? R.color.recent_accent_loss_dark : R.color.recent_accent_loss_light);
            }
            NumberFormat format = NumberFormat.getPercentInstance();
            format.setMaximumFractionDigits(1);
            String formatted = format.format((double) difference / current.size());
            percentChange = getString(R.string.recent_accent_percent_change, difference > 0 ? "+" + formatted : formatted);
        }
        add(content, label(percentChange, 14, percentColor, false), -1, -2, 4);
        addRecentAccentPreviewHeading(content, getString(R.string.recent_accent_result_title));
        Set<Integer> restored = new LinkedHashSet<>(result);
        restored.removeAll(current);
        Set<Integer> removed = new LinkedHashSet<>(current);
        removed.removeAll(result);
        String totals = getString(R.string.recent_accent_result_counts, restored.size(), removed.size());
        add(content, label(totals, 14, colors.secondaryText, false), -1, -2, 8);

        if (result.isEmpty()) {
            add(content, label(getString(R.string.recent_accent_result_empty), 14, colors.secondaryText, false), -1, -2, 8);
        }
        for (int color : result) {
            addRecentAccentPreviewColor(content, color, restored.contains(color));
        }

        if (!removed.isEmpty()) {
            addRecentAccentPreviewHeading(content, getString(R.string.recent_accent_result_removed));
            for (int color : removed) {
                addRecentAccentPreviewColor(content, color, false);
            }
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, dimensions(-1, -2));
        return scroll;
    }

    private void addRecentAccentPreviewHeading(LinearLayout content, String title) {
        TextView heading = label(title, 15, colors.text, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        add(content, heading, -1, -2, 16);
    }

    private void addRecentAccentPreviewColor(LinearLayout content, int color, boolean restored) {
        LinearLayout entry = row();
        View swatch = new View(this);
        GradientDrawable background = shape(color, 5);
        background.setStroke(dp(1), colors.secondaryText);
        swatch.setBackground(background);
        entry.addView(swatch, dimensions(20, 20));

        String hex = AccentChoice.formatHex(color);
        String description = restored ? getString(R.string.recent_accent_result_restored, hex) : hex;
        TextView text = label(description, 14, restored ? colors.accent : colors.text, restored);
        padding(text, 8, 3, 0, 3);
        entry.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        add(content, entry, -1, -2, 4);
    }

    private void addRecentAccentActionList(LinearLayout actions, int title, ArrayDeque<RecentAccentRemoval> removals,
                                           IntConsumer applyThrough) {
        TextView heading = label(getString(title, removals.size()), 15, colors.text, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        add(actions, heading, -1, -2, 12);
        if (removals.isEmpty()) {
            add(actions, label(getString(R.string.recent_accent_no_actions), 13, colors.secondaryText, false), -1, -2, 6);
        }
        Iterator<RecentAccentRemoval> steps = removals.descendingIterator();
        for (int index = 1; steps.hasNext(); index++) {
            int count = index;
            String description = recentAccentActionDescription(steps.next());
            Button action = button(description, false, () -> applyThrough.accept(count));
            action.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            action.setMinimumHeight(dp(48));
            action.setContentDescription(getString(title, count) + "\n" + description);
            add(actions, action, -1, -2, 6);
        }
    }

    private View recentAccentSwatch(AccentColorPicker picker, int color, Runnable removeColor) {
        String hex = AccentChoice.formatHex(color);
        LinearLayout entry = row();
        Button swatch = button(hex, false, () -> picker.setSelectedColor(color));
        int foreground = textOnColor(color);
        swatch.setTextColor(foreground);
        swatch.setContentDescription("Usar cor " + hex);
        RippleDrawable background = clickable(color, 12, foreground);
        ((GradientDrawable) background.getDrawable(0)).setStroke(dp(1), (foreground & 0xFFFFFF) | 0x44000000);
        swatch.setBackground(background);
        entry.addView(swatch, dimensions(88, 48));
        Glyph remove = iconButton("close", "Remover cor " + hex + " do histórico", () -> dialogBuilder()
            .setTitle("Remover " + hex + " do histórico?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Remover", (dialog, which) -> removeColor.run())
            .show());
        entry.addView(remove, dimensions(48, 48));
        LinearLayout.LayoutParams size = dimensions(-2, 48);
        size.setMarginEnd(dp(8));
        entry.setLayoutParams(size);
        return entry;
    }

    private Set<Integer> recentAccents(boolean dark) {
        String history = preferences.getString(RECENT_ACCENTS, null);
        if (history != null) {
            return parseRecentAccents(history);
        }
        // Only older versions lack this key. An explicitly empty history must stay empty.
        LinkedHashSet<Integer> recent = new LinkedHashSet<>();
        for (boolean mode : new boolean[] {dark, !dark}) {
            if (preferences.contains(accentPreferenceKey(mode))) {
                recent.add(preferredAccent(mode).color(this, mode));
            }
        }
        return recent;
    }

    private static LinkedHashSet<Integer> parseRecentAccents(String history) {
        LinkedHashSet<Integer> recent = new LinkedHashSet<>();
        for (String value : history.split(",")) {
            Integer color = AccentChoice.parseHex(value);
            if (color != null) {
                recent.add(color);
                if (recent.size() == RECENT_ACCENT_LIMIT) {
                    break;
                }
            }
        }
        return recent;
    }

    private void saveRecentAccentHistory(SharedPreferences.Editor editor, String history) {
        JSONArray undo = new JSONArray();
        JSONArray redo = new JSONArray();
        undoRemovals.forEach(removal -> undo.put(recentAccentSnapshot(removal, removal.before())));
        redoRemovals.forEach(removal -> redo.put(recentAccentSnapshot(removal, removal.after())));
        editor.putString(RECENT_ACCENTS, history)
            .putString(RECENT_ACCENT_UNDO, undo.toString())
            .putString(RECENT_ACCENT_REDO, redo.toString())
            .apply();
    }

    private static Object recentAccentSnapshot(RecentAccentRemoval removal, String colors) {
        return removal.clearsHistory() ? new JSONObject(Collections.singletonMap("clear", colors)) : colors;
    }

    private void loadRecentAccentRemovals(ArrayDeque<RecentAccentRemoval> removals, String key, boolean undo) {
        String current = preferences.getString(RECENT_ACCENTS, null);
        if (current == null) {
            return;
        }
        ArrayDeque<RecentAccentRemoval> restored = new ArrayDeque<>();
        try {
            JSONArray snapshots = new JSONArray(preferences.getString(key, "[]"));
            if (snapshots.length() > RECENT_ACCENT_LIMIT) {
                return;
            }
            // The last saved step is next. Each older step starts at the resulting list.
            for (int i = snapshots.length() - 1; i >= 0; i--) {
                JSONObject clearSnapshot = snapshots.optJSONObject(i);
                String snapshot = clearSnapshot != null ? clearSnapshot.getString("clear") : snapshots.getString(i);
                String before = undo ? snapshot : current;
                String after = undo ? current : snapshot;
                LinkedHashSet<Integer> colors = parseRecentAccents(before);
                if (colors.isEmpty() || !serializeRecentAccents(colors).equals(before)) {
                    return;
                }
                if (clearSnapshot != null && !after.isEmpty()) {
                    return;
                }
                if (after.isEmpty() && (clearSnapshot != null || colors.size() > 1)) {
                    restored.addFirst(new RecentAccentRemoval(null, -1, before, after));
                } else {
                    Set<Integer> removed = new LinkedHashSet<>(colors);
                    removed.removeAll(parseRecentAccents(after));
                    if (removed.size() != 1) {
                        return;
                    }
                    int color = removed.iterator().next();
                    int position = new ArrayList<>(colors).indexOf(color);
                    colors.remove(color);
                    if (!serializeRecentAccents(colors).equals(after)) {
                        return;
                    }
                    restored.addFirst(new RecentAccentRemoval(color, position, before, after));
                }
                current = snapshot;
            }
        } catch (JSONException | ClassCastException ignored) {
            return;
        }
        removals.addAll(restored);
    }

    private void copyVisualAccent(int color) {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        if (clipboard == null) {
            toast("Área de transferência indisponível.");
            return;
        }
        String hex = AccentChoice.formatHex(color);
        clipboard.setPrimaryClip(ClipData.newPlainText("Código HEX", hex));
        if (Build.VERSION.SDK_INT < 33) {
            toast("Código " + hex + " copiado.");
        }
    }

    private void pasteVisualAccent(AccentColorPicker picker) {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        if (clipboard == null) {
            toast("Área de transferência indisponível.");
            return;
        }
        ClipData clip = clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            toast("A área de transferência está vazia.");
            return;
        }
        CharSequence text = clip.getItemAt(0).getText();
        Integer color = text == null ? null : AccentChoice.parseHex(text.toString());
        if (color == null) {
            toast("Copie um código HEX de seis dígitos, como #3A6FD8.");
            return;
        }
        picker.setSelectedColor(color);
    }

    private void chooseHexAccent(boolean dark, AccentChoice current) {
        LinearLayout panel = column();
        padding(panel, 24, 8, 24, 8);
        TextView instructions = label("Digite seis dígitos hexadecimais, como #3A6FD8.", 14,
            colors.secondaryText, false);
        panel.addView(instructions);
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setHint("#RRGGBB");
        input.setText(AccentChoice.formatHex(current.color(this, dark)));
        input.setSelectAllOnFocus(true);
        styleAccentInput(input);
        add(panel, input, -1, -2, 8);

        TextView preview = label("Prévia do destaque", 14, colors.text, true);
        preview.setGravity(Gravity.CENTER);
        add(panel, preview, -1, 48, 10);
        Runnable updatePreview = () -> {
            Integer color = AccentChoice.parseHex(input.getText().toString());
            preview.setBackground(shape(color == null ? colors.tint : color, 12));
            preview.setTextColor(color == null ? colors.text : textOnColor(color));
        };
        updatePreview.run();
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                updatePreview.run();
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        AlertDialog dialog = dialogBuilder()
            .setTitle(dark ? "Código HEX do tema escuro" : "Código HEX do tema claro")
            .setView(panel)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar", null)
            .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            Integer color = AccentChoice.parseHex(input.getText().toString());
            if (color == null) {
                input.setError("Use seis dígitos de 0 a 9 ou de A a F.");
                return;
            }
            dialog.dismiss();
            saveAccent(dark, AccentChoice.formatHex(color));
        });
    }

    private void saveAccent(boolean dark, String value) {
        String key = accentPreferenceKey(dark);
        if (value.equals(preferences.getString(key, AccentPalette.DEFAULT.name()))) {
            return;
        }
        LinkedHashSet<Integer> recent = new LinkedHashSet<>();
        recent.add(AccentChoice.fromPreference(value).color(this, dark));
        recent.addAll(recentAccents(dark));
        String history = serializeRecentAccents(recent);
        if (!history.equals(preferences.getString(RECENT_ACCENTS, null))) {
            undoRemovals.clear();
            redoRemovals.clear();
        }
        saveRecentAccentHistory(preferences.edit().putString(key, value), history);
        if (dark == darkTheme) {
            recreate();
        } else {
            toast(dark ? "Cor salva para o tema escuro." : "Cor salva para o tema claro.");
        }
    }

    private static String serializeRecentAccents(Set<Integer> recent) {
        return recent.stream().limit(RECENT_ACCENT_LIMIT).map(AccentChoice::formatHex)
            .collect(Collectors.joining(","));
    }

    private static int textOnColor(int color) {
        return Color.luminance(color) >= 0.179f ? Color.BLACK : Color.WHITE;
    }

    private static int readableAccent(int color, int background, int surface, boolean dark) {
        int target = dark ? Color.WHITE : Color.BLACK;
        // Preserve the submitted HEX on filled buttons. Adjust foregrounds against the app surfaces.
        for (int step = 0; step < 32; step++) {
            int candidate = blend(color, target, step / 32f);
            if (contrast(candidate, background) >= 4.5f && contrast(candidate, surface) >= 4.5f
                    && contrast(candidate, blend(background, candidate, 0.14f)) >= 4.5f) {
                return candidate;
            }
        }
        return target;
    }

    private static float contrast(int first, int second) {
        float one = Color.luminance(first) + 0.05f;
        float two = Color.luminance(second) + 0.05f;
        return Math.max(one, two) / Math.min(one, two);
    }

    private static int blend(int background, int accent, float amount) {
        float remaining = 1f - amount;
        return Color.rgb(Math.round(Color.red(background) * remaining + Color.red(accent) * amount),
            Math.round(Color.green(background) * remaining + Color.green(accent) * amount),
            Math.round(Color.blue(background) * remaining + Color.blue(accent) * amount));
    }

    int illustrationColor(int original, float amount) {
        return activeAccent.isDefault() ? original : blend(colors.background, colors.accent, amount);
    }

    boolean isDarkTheme() {
        return darkTheme;
    }

    private void renderWelcome() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout page = column();
        padding(page, 22, 14, 22, 24);
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout card = column();
        padding(card, 22, 8, 22, 26);
        card.setBackground(shape(colors.tint, 30));
        card.addView(new Glyph(this, "hero", colors.accent, Color.TRANSPARENT, 0, 0), dimensions(-1, 202));
        TextView title = label("Seus arquivos", 35, colors.text, true);
        title.setLetterSpacing(-0.045f);
        card.addView(title);
        TextView description = label("Escolha uma pasta para abrir, buscar e organizar seus arquivos.", 16, colors.secondaryText, false);
        description.setLineSpacing(dp(3), 1);
        add(card, description, -1, -2, 8);
        Button connect = button("Escolher pasta", true, this::chooseFolder);
        add(card, connect, -1, 54, 22);
        page.addView(card, dimensions(-1, -2));

        LinearLayout permission = row();
        padding(permission, 8, 0, 8, 0);
        permission.addView(new Glyph(this, "lock", colors.accent, colors.tint, 12, 19), dimensions(38, 38));
        TextView note = label("O Android dá acesso à pasta que você escolher e às subpastas dela.", 14, colors.secondaryText, false);
        padding(note, 12, 0, 0, 0);
        permission.addView(note, new LinearLayout.LayoutParams(0, -2, 1));
        add(page, permission, -1, -2, 20);
    }

    private void renderBrowser() {
        LinearLayout controls = column();
        padding(controls, 20, 6, 20, 0);
        screen.addView(controls);
        breadcrumbScroll = new HorizontalScrollView(this);
        breadcrumbScroll.setHorizontalScrollBarEnabled(false);
        breadcrumbs = row();
        breadcrumbScroll.addView(breadcrumbs);
        controls.addView(breadcrumbScroll, dimensions(-1, 44));
        currentTitle = label("", 33, colors.text, true);
        currentTitle.setLetterSpacing(-0.04f);
        currentTitle.setMaxLines(2);
        currentTitle.setEllipsize(TextUtils.TruncateAt.END);
        controls.addView(currentTitle);

        LinearLayout searchBox = row();
        padding(searchBox, 10, 0, 4, 0);
        searchBox.setBackground(shape(colors.surface, 16));
        searchBox.addView(new Glyph(this, "search", colors.accent, Color.TRANSPARENT, 0, 21), dimensions(28, 48));
        search = new EditText(this);
        styleAccentInput(search);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(colors.text);
        search.setHintTextColor(colors.secondaryText);
        search.setHint("Buscar nesta pasta");
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setBackgroundColor(Color.TRANSPARENT);
        padding(search, 5, 0, 0, 0);
        searchBox.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        Glyph clear = iconButton("close", "Limpar busca", () -> search.setText(""));
        searchBox.addView(clear, dimensions(46, 48));
        search.setText(query);
        clear.setVisibility(query.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                query = value.toString();
                clear.setVisibility(query.isEmpty() ? View.INVISIBLE : View.VISIBLE);
                if (!loading && !loadFailed) {
                    showEntries();
                }
            }
            @Override public void afterTextChanged(Editable value) {}
        });
        add(controls, searchBox, -1, 52, 14);

        folderOptions = row();
        count = label("", 13, colors.secondaryText, true);
        folderOptions.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        selectSearchResults = button("Selecionar resultados", false, this::selectSearchResults);
        selectSearchResults.setMinimumHeight(dp(48));
        padding(selectSearchResults, 6, 0, 6, 0);
        LinearLayout.LayoutParams resultsParams = new LinearLayout.LayoutParams(0, -2, 3);
        resultsParams.rightMargin = dp(6);
        folderOptions.addView(selectSearchResults, resultsParams);
        sortButton = button(SORT_LABELS[sort] + " ▾", false, this::chooseSort);
        sortButton.setContentDescription("Ordenar por " + SORT_LABELS[sort]);
        folderOptions.addView(sortButton, dimensions(-2, 48));
        newFolder = button("+ Pasta", false, this::createFolder);
        newFolder.setContentDescription("Nova pasta");
        LinearLayout.LayoutParams buttonParams = dimensions(-2, 48);
        buttonParams.leftMargin = dp(6);
        folderOptions.addView(newFolder, buttonParams);
        add(controls, folderOptions, -1, -2, 8);

        selectionOptions = column();
        selectionCount = label("", 15, colors.text, true);
        selectionOptions.addView(selectionCount, dimensions(-1, -2));
        selectResultsInSelection = button("Selecionar resultados", false, this::selectSearchResults);
        Button invertResults = button("Inverter resultados", false, this::invertSearchResults);
        deselectResultsInSelection = button("Desmarcar resultados", false, this::deselectSearchResults);
        searchSelectionCommands = row();
        for (Button command : new Button[]{selectResultsInSelection, invertResults, deselectResultsInSelection}) {
            command.setMinimumHeight(dp(48));
            padding(command, 6, 0, 6, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
            params.leftMargin = command == selectResultsInSelection ? 0 : dp(6);
            searchSelectionCommands.addView(command, params);
        }
        add(selectionOptions, searchSelectionCommands, -1, -2, 6);
        selectAll = button("Selecionar todos", false, this::selectAllFiles);
        selectAll.setContentDescription("Selecionar todos os arquivos da pasta");
        invertSelection = button("Inverter seleção", false, this::invertSelection);
        Button deselectAll = button("Desmarcar todos", false, this::clearSelection);
        LinearLayout selectionCommands = row();
        for (Button command : new Button[]{selectAll, invertSelection, deselectAll}) {
            command.setMinimumHeight(dp(48));
            padding(command, 6, 0, 6, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
            params.leftMargin = command == selectAll ? 0 : dp(6);
            selectionCommands.addView(command, params);
        }
        add(selectionOptions, selectionCommands, -1, -2, 6);
        LinearLayout actions = row();
        for (BatchAction action : BatchAction.values()) {
            Button button = button(action.label, false, () -> applySelection(action));
            selectionActions[action.ordinal()] = button;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1);
            if (action != BatchAction.COPY) {
                params.leftMargin = dp(6);
            }
            actions.addView(button, params);
        }
        selectionOptions.addView(actions, dimensions(-1, 48));
        add(controls, selectionOptions, -1, -2, 8);

        content = new FrameLayout(this);
        screen.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        list = new ListView(this);
        list.setDivider(null);
        list.setClipToPadding(false);
        list.setSelector(android.R.color.transparent);
        padding(list, 20, 0, 20, 12);
        adapter = new FileAdapter();
        list.setAdapter(adapter);
        content.addView(list, new FrameLayout.LayoutParams(-1, -1));

        transferBar = row();
        padding(transferBar, 12, 2, 5, 2);
        transferBar.setBackground(shape(colors.tint, 16));
        LinearLayout.LayoutParams footer = dimensions(-1, 54);
        footer.setMargins(dp(20), dp(4), dp(20), dp(10));
        screen.addView(transferBar, footer);
        updateActions();
        refreshBreadcrumbs();
    }

    private void chooseFolder() {
        if (working) {
            toast("Aguarde a operação em andamento.");
            return;
        }
        hideKeyboard();
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.addFlags(GRANTS | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try {
            startActivityForResult(picker, PICK_FOLDER);
        } catch (ActivityNotFoundException failure) {
            toast("O seletor de pastas não está disponível neste Android.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_FOLDER || result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri chosenTree = data.getData();
        int flags = data.getFlags();
        try {
            if ((flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) == 0) {
                throw new SecurityException("Sem permissão de leitura");
            }
            int mode = (flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0
                ? Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                : Intent.FLAG_GRANT_READ_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(chosenTree, mode);
        } catch (SecurityException failure) {
            toast("O Android não autorizou o acesso a essa pasta.");
            return;
        }

        Uri root = DocumentsContract.buildDocumentUriUsingTree(
            chosenTree, DocumentsContract.getTreeDocumentId(chosenTree));
        switchTree(chosenTree, Collections.singletonList(new Crumb(root, "Pasta autorizada")));
    }

    private void switchTree(Uri target, List<Crumb> targetPath) {
        Uri previous = tree;
        tree = target;
        writable = hasWriteGrant();
        preferences.edit().putString("folder", tree.toString()).apply();
        releaseUnusedGrant(previous);
        path.clear();
        path.addAll(copyPath(targetPath));
        transfer = null;
        selected.clear();
        query = "";
        render();
        load(true);
    }

    private UriPermission grantFor(Uri target) {
        for (UriPermission grant : getContentResolver().getPersistedUriPermissions()) {
            if (grant.getUri().equals(target)) {
                return grant;
            }
        }
        return null;
    }

    private boolean hasWriteGrant() {
        UriPermission grant = grantFor(tree);
        return grant != null && grant.isWritePermission();
    }

    private void releaseUnusedGrant(Uri target) {
        if (target == null || target.equals(tree)
                || favorites.values().stream().anyMatch(favorite -> favorite.tree.equals(target))) {
            return;
        }
        UriPermission grant = grantFor(target);
        if (grant != null) {
            int mode = (grant.isReadPermission() ? Intent.FLAG_GRANT_READ_URI_PERMISSION : 0)
                | (grant.isWritePermission() ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : 0);
            try {
                getContentResolver().releasePersistableUriPermission(target, mode);
            } catch (SecurityException ignored) {
                // Android can revoke a previously saved permission independently.
            }
        }
    }

    private void loadFavorites() {
        try {
            JSONArray saved = new JSONArray(preferences.getString("favorites", "[]"));
            for (int index = 0; index < saved.length(); index++) {
                JSONObject item = saved.getJSONObject(index);
                Uri savedTree = Uri.parse(item.getString("tree"));
                JSONArray crumbs = item.getJSONArray("path");
                List<Crumb> savedPath = new ArrayList<>();
                for (int position = 0; position < crumbs.length(); position++) {
                    JSONObject crumb = crumbs.getJSONObject(position);
                    savedPath.add(new Crumb(Uri.parse(crumb.getString("uri")), crumb.getString("name")));
                }
                if (!savedPath.isEmpty()) {
                    Favorite favorite = new Favorite(savedTree, savedPath, item.optLong("addedAt", 0L),
                        item.optLong("lastAccessedAt", 0L), item.optLong("accessCount", 0L));
                    favorites.put(favorite.folder().uri, favorite);
                }
            }
        } catch (JSONException failure) {
            Log.w("Pasta", "Could not read saved favorites", failure);
        }
    }

    private void saveFavorites() {
        JSONArray saved = new JSONArray();
        try {
            for (Favorite favorite : favorites.values()) {
                JSONObject item = new JSONObject();
                item.put("tree", favorite.tree.toString());
                item.put("addedAt", favorite.addedAt);
                item.put("lastAccessedAt", favorite.lastAccessedAt);
                item.put("accessCount", favorite.accessCount);
                JSONArray crumbs = new JSONArray();
                for (Crumb crumb : favorite.path) {
                    JSONObject part = new JSONObject();
                    part.put("uri", crumb.uri.toString());
                    part.put("name", crumb.name);
                    crumbs.put(part);
                }
                item.put("path", crumbs);
                saved.put(item);
            }
            preferences.edit().putString("favorites", saved.toString()).apply();
        } catch (JSONException failure) {
            throw new IllegalStateException("Could not save favorites", failure);
        }
    }

    private void toggleFavorite(Documents.Entry child) {
        Uri uri = child == null ? current().uri : child.uri;
        if (favorites.containsKey(uri)) {
            removeFavorite(uri);
        } else {
            List<Crumb> favoritePath = new ArrayList<>(path);
            if (child != null) {
                favoritePath.add(new Crumb(child.uri, child.name));
            }
            favorites.put(uri, new Favorite(tree, favoritePath, System.currentTimeMillis(), 0L, 0L));
            saveFavorites();
            toast("Pasta adicionada aos favoritos.");
        }
    }

    private void removeFavorite(Uri uri) {
        Favorite removed = favorites.remove(uri);
        saveFavorites();
        releaseUnusedGrant(removed.tree);
        toast("Atalho removido dos favoritos.");
    }

    private void showFavorites() {
        if (working) {
            toast("Aguarde a operação em andamento.");
            return;
        }
        hideKeyboard();
        LinearLayout panel = column();
        padding(panel, 20, 8, 20, 8);
        LinearLayout shortcuts = column();
        ScrollView scroll = new ScrollView(this);

        AlertDialog dialog = dialogBuilder()
            .setTitle("Favoritos")
            .setView(panel)
            .setPositiveButton("Fechar", null)
            .create();
        if (tree != null && !loading && !loadFailed) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, favoriteCurrentAction(),
                (prompt, which) -> toggleFavorite(null));
        }
        FavoriteDrag drag = new FavoriteDrag(scroll, shortcuts, dp(32), dp(6), shape((colors.accent & 0x00FFFFFF) | 0x22000000, 13));
        dialog.setOnDismissListener(closedDialog -> {
            drag.clear();
            favoriteSectionTotals.clear();
        });
        LinearLayout actions = row();
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        Button sortButton = button("Ordenar", false, () -> {});
        Button orderButton = button("Reorganizar", false, () -> {});
        actions.addView(sortButton, dimensions(-2, 48));
        LinearLayout.LayoutParams orderSize = dimensions(-2, 48);
        orderSize.leftMargin = dp(8);
        actions.addView(orderButton, orderSize);
        panel.addView(actions, dimensions(-1, -2));
        Switch groupByStorage = new Switch(this);
        styleAccentSwitch(groupByStorage);
        groupByStorage.setText("Agrupar por armazenamento");
        groupByStorage.setTextOn("Ativado");
        groupByStorage.setTextOff("Desativado");
        groupByStorage.setTextColor(colors.text);
        groupByStorage.setMinHeight(dp(48));
        groupByStorage.setChecked(preferences.getBoolean(GROUP_FAVORITES, false));
        panel.addView(groupByStorage, dimensions(-1, -2));
        Runnable refresh = () -> {
            populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, false);
            scroll.scrollTo(0, 0);
        };
        LinearLayout sectionOptions = column();
        sectionOptions.addView(favoriteSectionSwitch("Mostrar tamanho das seções", SHOW_SECTION_SIZES, refresh),
            dimensions(-1, -2));
        sectionOptions.addView(favoriteSectionSwitch("Mostrar arquivos por seção", SHOW_SECTION_FILE_COUNTS, refresh),
            dimensions(-1, -2));
        sectionOptions.addView(favoriteSectionSwitch("Mostrar subpastas por seção", SHOW_SECTION_SUBFOLDER_COUNTS, refresh),
            dimensions(-1, -2));
        sectionOptions.addView(favoriteSectionSwitch("Mostrar modificação mais recente por seção",
            SHOW_SECTION_LAST_MODIFIED, refresh), dimensions(-1, -2));
        sectionOptions.addView(favoriteSectionSwitch("Mostrar modificação mais antiga por seção",
            SHOW_SECTION_OLDEST_MODIFIED, refresh), dimensions(-1, -2));
        sectionOptions.addView(favoriteSectionSwitch("Mostrar criação mais recente por seção",
            SHOW_SECTION_LATEST_CREATION, refresh), dimensions(-1, -2));
        sectionOptions.setVisibility(groupByStorage.isChecked() ? View.VISIBLE : View.GONE);
        LinearLayout scrollContent = column();
        scrollContent.addView(sectionOptions, dimensions(-1, -2));
        scrollContent.addView(shortcuts, dimensions(-1, -2));
        scroll.addView(scrollContent);
        panel.addView(scroll, dimensions(-1, -2));

        sortButton.setOnClickListener(view -> showFavoriteSortOptions(view, sort -> {
            if (sort == FavoriteSort.LARGEST || sort == FavoriteSort.SMALLEST
                    || sort == FavoriteSort.MOST_FILES || sort == FavoriteSort.FEWEST_FILES
                    || sort == FavoriteSort.MOST_SUBFOLDERS || sort == FavoriteSort.FEWEST_SUBFOLDERS
                    || sort == FavoriteSort.MODIFIED_RECENT || sort == FavoriteSort.MODIFIED_OLDEST) {
                sortFavoritesByFolderData(sort, dialog, refresh);
            } else {
                sortFavorites(sort);
                refresh.run();
                if ((sort == FavoriteSort.CREATED_RECENT || sort == FavoriteSort.CREATED_OLDEST)
                        && favorites.values().stream()
                        .noneMatch(favorite -> folderCreationTime(favorite.folder().uri) > 0L)) {
                    toast("Nenhum favorito tem data de criação registrada.");
                } else {
                    toast(sort.confirmation);
                }
            }
        }));
        groupByStorage.setOnCheckedChangeListener((toggle, grouped) -> {
            preferences.edit().putBoolean(GROUP_FAVORITES, grouped).apply();
            sectionOptions.setVisibility(grouped ? View.VISIBLE : View.GONE);
            refresh.run();
        });
        orderButton.setOnClickListener(view -> {
            boolean reordering = !orderButton.isSelected();
            groupByStorage.setVisibility(reordering ? View.GONE : View.VISIBLE);
            sectionOptions.setVisibility(!reordering && groupByStorage.isChecked() ? View.VISIBLE : View.GONE);
            populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, reordering);
        });
        populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, false);
        dialog.show();
    }

    private Switch favoriteSectionSwitch(String label, String preference, Runnable refresh) {
        Switch toggle = new Switch(this);
        styleAccentSwitch(toggle);
        toggle.setText(label);
        toggle.setTextOn("Ativado");
        toggle.setTextOff("Desativado");
        toggle.setTextColor(colors.text);
        toggle.setMinHeight(dp(48));
        toggle.setChecked(preferences.getBoolean(preference, false));
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            preferences.edit().putBoolean(preference, enabled).apply();
            refresh.run();
        });
        return toggle;
    }

    private void showFavoriteSortOptions(View anchor, Consumer<FavoriteSort> onSort) {
        PopupMenu menu = new PopupMenu(this, anchor);
        for (FavoriteSort sort : FavoriteSort.values()) {
            menu.getMenu().add(sort.label).setOnMenuItemClickListener(item -> {
                onSort.accept(sort);
                return true;
            });
        }
        menu.show();
    }

    private void sortFavoritesByFolderData(FavoriteSort sort, AlertDialog favoritesDialog, Runnable refresh) {
        Documents.FolderMeasure measure;
        String progressTitle;
        switch (sort) {
            case MOST_FILES:
            case FEWEST_FILES:
                measure = Documents.FolderMeasure.FILE_COUNT;
                progressTitle = "Contando os arquivos das pastas…";
                break;
            case MOST_SUBFOLDERS:
            case FEWEST_SUBFOLDERS:
                measure = Documents.FolderMeasure.SUBFOLDER_COUNT;
                progressTitle = "Contando as subpastas…";
                break;
            case MODIFIED_RECENT:
            case MODIFIED_OLDEST:
                measure = Documents.FolderMeasure.LAST_MODIFIED;
                progressTitle = "Consultando as datas de modificação…";
                break;
            default:
                measure = Documents.FolderMeasure.SIZE;
                progressTitle = "Calculando o tamanho das pastas…";
                break;
        }
        boolean ascending = sort == FavoriteSort.SMALLEST || sort == FavoriteSort.FEWEST_FILES
            || sort == FavoriteSort.FEWEST_SUBFOLDERS || sort == FavoriteSort.MODIFIED_OLDEST;
        List<Favorite> ordered = new ArrayList<>(favorites.values());
        CancellationSignal signal = new CancellationSignal();
        AlertDialog progress = dialogBuilder()
            .setTitle(progressTitle)
            .setNegativeButton("Cancelar", null)
            .create();
        progress.setOnDismissListener(dismissed -> {
            signal.cancel();
            if (favoriteScanProgress == progress) {
                favoriteScanProgress = null;
            }
        });
        favoriteScanProgress = progress;
        progress.show();

        io.execute(() -> {
            HashMap<Uri, Long> totals = new HashMap<>();
            for (Favorite favorite : ordered) {
                if (signal.isCanceled()) {
                    return;
                }
                Uri folder = favorite.folder().uri;
                try {
                    long value = documents.measureFolder(folder, signal, measure);
                    if (measure != Documents.FolderMeasure.LAST_MODIFIED || value > 0L) {
                        totals.put(folder, value);
                    }
                } catch (IOException | RuntimeException failure) {
                    if (signal.isCanceled()) {
                        return;
                    }
                    Log.w("Pasta", "Could not measure favorite folder", failure);
                }
            }
            Comparator<Favorite> byTotal = Comparator.comparingLong(favorite ->
                totals.getOrDefault(favorite.folder().uri, 0L));
            ordered.sort(Comparator.comparing((Favorite favorite) -> !totals.containsKey(favorite.folder().uri))
                .thenComparing(ascending ? byTotal : byTotal.reversed()));

            runOnUiThread(() -> {
                if (closed || !progress.isShowing()) {
                    return;
                }
                progress.dismiss();
                if (favoritesDialog.isShowing()) {
                    saveFavoriteOrder(ordered);
                    refresh.run();
                    if (totals.size() == ordered.size()) {
                        toast(sort.confirmation);
                    } else if (measure == Documents.FolderMeasure.LAST_MODIFIED) {
                        toast("Pastas com data de modificação indisponível ficaram no fim.");
                    } else {
                        toast(measure == Documents.FolderMeasure.SIZE
                            ? "Pastas com tamanho indisponível ficaram no fim."
                            : "Pastas com contagem indisponível ficaram no fim.");
                    }
                }
            });
        });
    }

    private void sortFavorites(FavoriteSort sort) {
        List<Favorite> ordered = new ArrayList<>(favorites.values());
        if (sort == FavoriteSort.CLOUD_FIRST || sort == FavoriteSort.CLOUD_LAST) {
            boolean preferCloud = sort == FavoriteSort.CLOUD_FIRST;
            HashMap<String, Boolean> cloudProviders = new HashMap<>();
            ordered.sort(Comparator.comparing(favorite -> cloudProviders.computeIfAbsent(
                favorite.tree.getAuthority(), this::isCloudStorageProvider) != preferCloud));
        } else if (sort == FavoriteSort.INTERNAL_FIRST || sort == FavoriteSort.INTERNAL_LAST
                || sort == FavoriteSort.EXTERNAL_FIRST || sort == FavoriteSort.EXTERNAL_LAST) {
            boolean matchRemovable = sort == FavoriteSort.EXTERNAL_FIRST || sort == FavoriteSort.EXTERNAL_LAST;
            boolean placeLast = sort == FavoriteSort.INTERNAL_LAST || sort == FavoriteSort.EXTERNAL_LAST;
            HashMap<String, StorageVolume> volumes = storageVolumesById();
            ordered.sort(Comparator.comparing(favorite -> {
                StorageVolume volume = volumes.get(storageVolumeId(favorite.tree));
                boolean matches = volume != null && volume.isRemovable() == matchRemovable;
                return placeLast ? matches : !matches;
            }));
        } else if (sort == FavoriteSort.VOLUME_ASC || sort == FavoriteSort.VOLUME_DESC) {
            HashMap<String, String> labels = storageVolumeNames();
            Comparator<Object> byName = nameCollator();
            ordered.sort(Comparator.comparing(favorite -> labels.get(storageVolumeId(favorite.tree)),
                Comparator.nullsLast(sort == FavoriteSort.VOLUME_DESC ? byName.reversed() : byName)));
        } else if (sort == FavoriteSort.PROVIDER_ASC || sort == FavoriteSort.PROVIDER_DESC) {
            HashMap<String, String> labels = new HashMap<>();
            for (Favorite favorite : ordered) {
                String authority = favorite.tree.getAuthority();
                if (!labels.containsKey(authority)) {
                    labels.put(authority, storageProviderName(authority));
                }
            }
            Comparator<Object> byName = nameCollator();
            ordered.sort(Comparator.comparing(favorite -> labels.get(favorite.tree.getAuthority()),
                Comparator.nullsLast(sort == FavoriteSort.PROVIDER_DESC ? byName.reversed() : byName)));
        } else if (sort == FavoriteSort.ROOT_ASC || sort == FavoriteSort.ROOT_DESC) {
            Comparator<Favorite> byRoot = Comparator.comparing(favorite -> favorite.path.get(0).name, nameCollator());
            ordered.sort(sort == FavoriteSort.ROOT_DESC ? byRoot.reversed() : byRoot);
        } else if (sort == FavoriteSort.PARENT_ASC || sort == FavoriteSort.PARENT_DESC) {
            Comparator<Object> byName = nameCollator();
            ordered.sort(Comparator.comparing(Favorite::parentName,
                Comparator.nullsLast(sort == FavoriteSort.PARENT_DESC ? byName.reversed() : byName)));
        } else if (sort == FavoriteSort.DEPTH_ASC || sort == FavoriteSort.DEPTH_DESC) {
            Comparator<Favorite> byDepth = Comparator.comparingInt(favorite -> favorite.path.size());
            ordered.sort(sort == FavoriteSort.DEPTH_DESC ? byDepth.reversed() : byDepth);
        } else if (sort == FavoriteSort.PATH_ASC || sort == FavoriteSort.PATH_DESC) {
            Collator collator = nameCollator();
            Comparator<Favorite> byPath = (first, second) -> compareFavoritePaths(first, second, collator);
            ordered.sort(sort == FavoriteSort.PATH_DESC ? byPath.reversed() : byPath);
        } else if (sort == FavoriteSort.CREATED_RECENT || sort == FavoriteSort.CREATED_OLDEST) {
            Comparator<Favorite> byCreation = Comparator.comparingLong(favorite ->
                folderCreationTime(favorite.folder().uri));
            ordered.sort(Comparator.comparing((Favorite favorite) -> folderCreationTime(favorite.folder().uri) == 0L)
                .thenComparing(sort == FavoriteSort.CREATED_RECENT ? byCreation.reversed() : byCreation));
        } else if (sort == FavoriteSort.MOST_ACCESSED || sort == FavoriteSort.LEAST_ACCESSED) {
            Comparator<Favorite> byFrequency = Comparator.comparingLong(favorite -> favorite.accessCount);
            ordered.sort(sort == FavoriteSort.MOST_ACCESSED ? byFrequency.reversed() : byFrequency);
        } else if (sort == FavoriteSort.LAST_ACCESS_RECENT || sort == FavoriteSort.LAST_ACCESS_OLDEST) {
            Comparator<Favorite> byAccess = Comparator.comparingLong(favorite -> favorite.lastAccessedAt);
            ordered.sort(Comparator.comparing((Favorite favorite) -> favorite.lastAccessedAt == 0L)
                .thenComparing(sort == FavoriteSort.LAST_ACCESS_RECENT ? byAccess.reversed() : byAccess));
        } else if (sort == FavoriteSort.RECENT || sort == FavoriteSort.OLDEST) {
            // Favorites saved before dates were recorded have addedAt = 0.
            Comparator<Favorite> byDate = Comparator.comparingLong(favorite -> favorite.addedAt);
            ordered.sort(sort == FavoriteSort.RECENT ? byDate.reversed() : byDate);
        } else {
            Comparator<Favorite> byName = Comparator.comparing(favorite -> favorite.folder().name, nameCollator());
            ordered.sort(sort == FavoriteSort.NAME_DESC ? byName.reversed() : byName);
        }
        saveFavoriteOrder(ordered);
    }

    private HashMap<String, String> storageVolumeNames() {
        HashMap<String, String> labels = new HashMap<>();
        storageVolumesById().forEach((id, volume) -> {
            String name = volume.getDescription(this);
            if (!TextUtils.isEmpty(name)) {
                labels.put(id, name);
            }
        });
        return labels;
    }

    private HashMap<String, StorageVolume> storageVolumesById() {
        HashMap<String, StorageVolume> volumes = new HashMap<>();
        StorageManager storage = getSystemService(StorageManager.class);
        if (storage == null) {
            return volumes;
        }
        for (StorageVolume volume : storage.getStorageVolumes()) {
            String id = volume.isPrimary() ? "primary" : volume.getUuid();
            if (id != null) {
                volumes.put(id.toLowerCase(Locale.ROOT), volume);
            }
        }
        return volumes;
    }

    private static String storageVolumeId(Uri tree) {
        if (!"com.android.externalstorage.documents".equals(tree.getAuthority())) {
            return null;
        }
        String documentId = DocumentsContract.getTreeDocumentId(tree);
        int separator = documentId.indexOf(':');
        if (separator < 0) {
            return null;
        }
        String id = documentId.substring(0, separator).toLowerCase(Locale.ROOT);
        // The system Documents shortcut points to the primary volume.
        return "home".equals(id) ? "primary" : id;
    }

    private boolean isCloudStorageProvider(String authority) {
        if (authority == null) {
            return false;
        }
        ProviderInfo provider = getPackageManager().resolveContentProvider(authority, 0);
        if (provider == null) {
            return false;
        }
        // The Android folder picker does not expose a cloud flag for document providers.
        switch (provider.packageName) {
            case "com.google.android.apps.docs":
            case "com.microsoft.skydrive":
            case "com.dropbox.android":
            case "com.box.android":
            case "com.nextcloud.client":
            case "com.owncloud.android":
            case "mega.privacy.android.app":
                return true;
            default:
                return false;
        }
    }

    private String storageProviderName(String authority) {
        if (authority == null) {
            return null;
        }
        PackageManager packages = getPackageManager();
        ProviderInfo provider = packages.resolveContentProvider(authority, 0);
        CharSequence label = provider == null ? null : provider.loadLabel(packages);
        return TextUtils.isEmpty(label) ? null : label.toString();
    }

    private static int compareFavoritePaths(Favorite first, Favorite second, Collator collator) {
        int sharedLength = Math.min(first.path.size(), second.path.size());
        for (int index = 0; index < sharedLength; index++) {
            int bySegment = collator.compare(first.path.get(index).name, second.path.get(index).name);
            if (bySegment != 0) {
                return bySegment;
            }
        }
        return Integer.compare(first.path.size(), second.path.size());
    }

    private String favoriteCurrentAction() {
        return favorites.containsKey(current().uri) ? "Remover pasta atual" : "Favoritar pasta atual";
    }

    private FavoriteStorage favoriteStorage(Uri tree, Map<String, StorageVolume> volumes,
                                           Map<String, Boolean> cloudProviders) {
        StorageVolume volume = volumes.get(storageVolumeId(tree));
        if (volume != null) {
            return volume.isRemovable() ? FavoriteStorage.EXTERNAL : FavoriteStorage.INTERNAL;
        }
        return cloudProviders.computeIfAbsent(tree.getAuthority(), this::isCloudStorageProvider)
            ? FavoriteStorage.CLOUD : FavoriteStorage.OTHER;
    }

    private void populateFavorites(LinearLayout shortcuts, AlertDialog dialog, Button orderButton,
                                   Button sortButton, FavoriteDrag drag, boolean reordering) {
        sortButton.setVisibility(!reordering && favorites.size() > 1 ? View.VISIBLE : View.GONE);
        orderButton.setVisibility(favorites.size() > 1 ? View.VISIBLE : View.GONE);
        orderButton.setSelected(reordering);
        orderButton.setText(reordering ? "Concluir" : "Reorganizar");
        shortcuts.removeAllViews();
        if (favorites.isEmpty()) {
            favoriteSectionTotals.clear();
            TextView empty = label("Nenhuma pasta favorita. Use o menu de uma pasta para favoritá-la.",
                14, colors.secondaryText, false);
            padding(empty, 4, 8, 4, 12);
            shortcuts.addView(empty);
            return;
        }

        List<Favorite> displayed = new ArrayList<>(favorites.values());
        Map<Uri, FavoriteStorage> sections = new HashMap<>();
        Map<FavoriteStorage, Set<Uri>> sectionFolders = new EnumMap<>(FavoriteStorage.class);
        Map<FavoriteStorage, Long> latestCreations = new EnumMap<>(FavoriteStorage.class);
        Map<FavoriteStorage, Runnable> sectionHeaders = new EnumMap<>(FavoriteStorage.class);
        boolean grouped = !reordering && preferences.getBoolean(GROUP_FAVORITES, false);
        boolean showSizes = grouped && preferences.getBoolean(SHOW_SECTION_SIZES, false);
        boolean showFileCounts = grouped && preferences.getBoolean(SHOW_SECTION_FILE_COUNTS, false);
        boolean showSubfolderCounts = grouped && preferences.getBoolean(SHOW_SECTION_SUBFOLDER_COUNTS, false);
        boolean showLastModified = grouped && preferences.getBoolean(SHOW_SECTION_LAST_MODIFIED, false);
        boolean showOldestModified = grouped && preferences.getBoolean(SHOW_SECTION_OLDEST_MODIFIED, false);
        boolean showLatestCreation = grouped && preferences.getBoolean(SHOW_SECTION_LATEST_CREATION, false);
        boolean showContents = showSizes || showFileCounts || showSubfolderCounts;
        if (grouped) {
            Map<String, StorageVolume> volumes = storageVolumesById();
            Map<String, Boolean> cloudProviders = new HashMap<>();
            for (Favorite favorite : displayed) {
                FavoriteStorage section = sections.computeIfAbsent(favorite.tree,
                    tree -> favoriteStorage(tree, volumes, cloudProviders));
                Uri folder = favorite.folder().uri;
                sectionFolders.computeIfAbsent(section, key -> new LinkedHashSet<>()).add(folder);
                if (showLatestCreation) {
                    latestCreations.merge(section, Math.max(0L, folderCreationTime(folder)), Math::max);
                }
            }
            displayed.sort(Comparator.comparing(favorite -> sections.get(favorite.tree)));
            Consumer<Boolean> setAllSectionsCollapsed = collapsed -> {
                SharedPreferences.Editor editor = preferences.edit();
                for (FavoriteStorage section : new LinkedHashSet<>(sections.values())) {
                    editor.putBoolean(favoriteSectionPreferenceKey(section), collapsed);
                }
                editor.apply();
                populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, false);
            };

            LinearLayout sectionActions = row();
            Button collapseAll = button("Recolher todas as seções", false, () -> setAllSectionsCollapsed.accept(true));
            Button expandAll = button("Expandir todas as seções", false, () -> setAllSectionsCollapsed.accept(false));
            collapseAll.setMinimumHeight(dp(48));
            expandAll.setMinimumHeight(dp(48));
            sectionActions.addView(collapseAll, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams expandSize = new LinearLayout.LayoutParams(0, -2, 1);
            expandSize.leftMargin = dp(8);
            sectionActions.addView(expandAll, expandSize);
            shortcuts.addView(sectionActions, dimensions(-1, -2));
        }
        FavoriteStorage previousSection = null;
        LinearLayout rows = shortcuts;
        for (Favorite favorite : displayed) {
            FavoriteStorage section = sections.get(favorite.tree);
            if (section != previousSection) {
                rows = addFavoriteSection(shortcuts, section, sectionFolders.get(section).size(),
                    showSizes, showFileCounts, showSubfolderCounts, showLastModified, showOldestModified,
                    latestCreations.get(section), sectionHeaders);
                previousSection = section;
            }
            Crumb folder = favorite.folder();
            LinearLayout shortcut = row();
            LinearLayout link = row();
            link.setMinimumHeight(dp(56));
            link.setBackground(clickable(colors.tint, 13, colors.accent));
            padding(link, 10, 6, 10, 6);
            link.addView(new Glyph(this, reordering ? "grip" : "folder", colors.accent,
                Color.TRANSPARENT, 0, 22), dimensions(28, 32));
            LinearLayout names = column();
            padding(names, 8, 0, 0, 0);
            names.addView(label(folder.name, 15, colors.text, true));
            String location = favorite.location();
            if (!location.isEmpty()) {
                TextView detail = label(location, 12, colors.secondaryText, false);
                detail.setSingleLine(true);
                detail.setEllipsize(TextUtils.TruncateAt.START);
                names.addView(detail);
            }
            link.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
            link.setFocusable(true);
            link.setContentDescription(location.isEmpty() ? "Abrir pasta " + folder.name
                : "Abrir pasta " + folder.name + ", " + location);
            shortcut.addView(link, new LinearLayout.LayoutParams(0, -2, 1));
            if (reordering) {
                link.setContentDescription("Segure e arraste " + folder.name);
                int index = shortcuts.getChildCount();
                Runnable refresh = () -> populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, true);
                link.setOnLongClickListener(view -> drag.start(view, index, target ->
                    moveFavorite(shortcuts, index, target, refresh)));
                addFavoriteArrow(shortcut, "up", "Subir " + folder.name, index > 0, () ->
                    moveFavorite(shortcuts, index, index - 1, refresh));
                addFavoriteArrow(shortcut, "down", "Descer " + folder.name, index < favorites.size() - 1, () ->
                    moveFavorite(shortcuts, index, index + 1, refresh));
            } else {
                link.setOnClickListener(view -> openFavorite(favorite, dialog));
                Glyph remove = iconButton("close", "Remover " + folder.name + " dos favoritos", () -> {
                    removeFavorite(folder.uri);
                    populateFavorites(shortcuts, dialog, orderButton, sortButton, drag, false);
                    Button currentAction = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
                    if (currentAction.getVisibility() == View.VISIBLE) {
                        currentAction.setText(favoriteCurrentAction());
                    }
                });
                shortcut.addView(remove, dimensions(48, 48));
            }
            add(rows, shortcut, -1, -2, 6);
        }
        if (showContents || showLastModified || showOldestModified) {
            favoriteSectionTotals.show(sectionFolders, sectionHeaders, showContents);
        } else {
            favoriteSectionTotals.clear();
        }
    }

    private static final class SectionTotal {
        final long bytes;
        final long files;
        final long subfolders;
        final long lastModified;
        final long oldestModified;

        SectionTotal(long bytes, long files, long subfolders, long lastModified, long oldestModified) {
            this.bytes = bytes;
            this.files = files;
            this.subfolders = subfolders;
            this.lastModified = lastModified;
            this.oldestModified = oldestModified;
        }
    }

    private final class FavoriteSectionTotals {
        private final Map<FavoriteStorage, SectionTotal> totals = new EnumMap<>(FavoriteStorage.class);
        private Map<FavoriteStorage, Set<Uri>> folders = Collections.emptyMap();
        private Map<FavoriteStorage, Runnable> headers = Collections.emptyMap();
        private CancellationSignal activeScan;
        private boolean includesContents;

        void show(Map<FavoriteStorage, Set<Uri>> currentFolders, Map<FavoriteStorage, Runnable> currentHeaders,
                  boolean includeContents) {
            if (!folders.equals(currentFolders) || (includeContents && !includesContents)) {
                clear();
                folders = currentFolders;
                includesContents = includeContents;
                CancellationSignal signal = new CancellationSignal();
                activeScan = signal;
                io.execute(() -> {
                    currentFolders.forEach((section, shortcuts) -> {
                        if (signal.isCanceled()) {
                            return;
                        }
                        SectionTotal total = sectionTotal(shortcuts, signal, includeContents);
                        runOnUiThread(() -> {
                            if (!closed && activeScan == signal) {
                                totals.put(section, total);
                                headers.get(section).run();
                            }
                        });
                    });
                });
            }
            headers = currentHeaders;
            headers.values().forEach(Runnable::run);
        }

        private SectionTotal sectionTotal(Set<Uri> shortcuts, CancellationSignal signal, boolean includeContents) {
            long bytes = 0L;
            long files = 0L;
            long subfolders = 0L;
            long lastModified = 0L;
            long oldestModified = 0L;
            boolean contentsAvailable = includeContents;
            for (Uri shortcut : shortcuts) {
                try {
                    signal.throwIfCanceled();
                    Documents.Entry folder = documents.readFolder(shortcut, signal);
                    if (folder.modified > 0L) {
                        lastModified = Math.max(lastModified, folder.modified);
                        if (oldestModified == 0L || folder.modified < oldestModified) {
                            oldestModified = folder.modified;
                        }
                    }
                    if (contentsAvailable) {
                        Documents.FolderContents contents = documents.folderContents(folder, signal);
                        bytes = Documents.FolderContents.sumSizes(bytes, contents.bytes);
                        files = Math.addExact(files, contents.files);
                        subfolders = Math.addExact(subfolders, contents.subfolders);
                    }
                } catch (IOException | RuntimeException failure) {
                    if (signal.isCanceled()) {
                        break;
                    }
                    contentsAvailable = false;
                    Log.w("Pasta", "Could not read favorite folder data", failure);
                }
            }
            return contentsAvailable ? new SectionTotal(bytes, files, subfolders, lastModified, oldestModified)
                : new SectionTotal(-1L, -1L, -1L, lastModified, oldestModified);
        }

        String sizeLabel(FavoriteStorage section) {
            SectionTotal total = totals.get(section);
            if (total == null) {
                return "Calculando tamanho…";
            }
            return total.bytes < 0L ? "Tamanho indisponível"
                : android.text.format.Formatter.formatShortFileSize(MainActivity.this, total.bytes);
        }

        String fileCountLabel(FavoriteStorage section) {
            SectionTotal total = totals.get(section);
            if (total == null) {
                return "Contando arquivos…";
            }
            if (total.files < 0L) {
                return "Contagem indisponível";
            }
            return NumberFormat.getIntegerInstance().format(total.files)
                + (total.files == 1L ? " arquivo" : " arquivos");
        }

        String subfolderCountLabel(FavoriteStorage section) {
            SectionTotal total = totals.get(section);
            if (total == null) {
                return "Contando subpastas…";
            }
            if (total.subfolders < 0L) {
                return "Contagem de subpastas indisponível";
            }
            return NumberFormat.getIntegerInstance().format(total.subfolders)
                + (total.subfolders == 1L ? " subpasta" : " subpastas");
        }

        void addModificationLabels(List<String> details, FavoriteStorage section, boolean showLatest, boolean showOldest) {
            SectionTotal total = totals.get(section);
            if (total == null) {
                details.add("Consultando datas de modificação…");
                return;
            }
            if (total.lastModified <= 0L) {
                details.add("Data de modificação indisponível");
                return;
            }
            if (showLatest) {
                details.add("Modificação mais recente " + formatFavoriteDate(total.lastModified));
            }
            if (showOldest) {
                details.add("Modificação mais antiga " + formatFavoriteDate(total.oldestModified));
            }
        }

        void clear() {
            if (activeScan != null) {
                activeScan.cancel();
                activeScan = null;
            }
            folders = Collections.emptyMap();
            headers = Collections.emptyMap();
            totals.clear();
        }
    }

    private String formatFavoriteDate(long time) {
        return android.text.format.DateFormat.getMediumDateFormat(this).format(new Date(time));
    }

    private static String favoriteSectionPreferenceKey(FavoriteStorage section) {
        return "collapsedFavoriteSection." + section.name();
    }

    private LinearLayout addFavoriteSection(LinearLayout shortcuts, FavoriteStorage section, int count,
                                            boolean showSize, boolean showFileCount, boolean showSubfolderCount,
                                            boolean showLastModified, boolean showOldestModified,
                                            Long latestCreation, Map<FavoriteStorage, Runnable> sectionHeaders) {
        String preferenceKey = favoriteSectionPreferenceKey(section);
        String title = section.label + " (" + count + ")";
        String countDescription = count == 1 ? "1 pasta favorita" : count + " pastas favoritas";
        LinearLayout body = column();
        Button heading = button(section.label, false, () -> {});
        heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(dp(48));
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }

        Runnable updateHeading = () -> {
            boolean collapsed = body.getVisibility() == View.GONE;
            List<String> details = new ArrayList<>(6);
            if (showSize) {
                details.add(favoriteSectionTotals.sizeLabel(section));
            }
            if (showFileCount) {
                details.add(favoriteSectionTotals.fileCountLabel(section));
            }
            if (showSubfolderCount) {
                details.add(favoriteSectionTotals.subfolderCountLabel(section));
            }
            if (showLastModified || showOldestModified) {
                favoriteSectionTotals.addModificationLabels(details, section, showLastModified, showOldestModified);
            }
            if (latestCreation != null) {
                details.add(latestCreation > 0L ? "Criação mais recente " + formatFavoriteDate(latestCreation)
                    : "Data de criação indisponível");
            }
            heading.setText((collapsed ? "▸  " : "▾  ") + title
                + (details.isEmpty() ? "" : " · " + TextUtils.join(" · ", details)));
            heading.setContentDescription((collapsed ? "Expandir " : "Recolher ") + section.label
                + ", " + countDescription + (details.isEmpty() ? "" : ", " + TextUtils.join(", ", details)));
        };
        body.setVisibility(preferences.getBoolean(preferenceKey, false) ? View.GONE : View.VISIBLE);
        updateHeading.run();
        if (showSize || showFileCount || showSubfolderCount || showLastModified || showOldestModified) {
            sectionHeaders.put(section, updateHeading);
        }
        heading.setOnClickListener(view -> {
            boolean collapsed = body.getVisibility() == View.VISIBLE;
            preferences.edit().putBoolean(preferenceKey, collapsed).apply();
            body.setVisibility(collapsed ? View.GONE : View.VISIBLE);
            updateHeading.run();
        });
        add(shortcuts, heading, -1, -2, 10);
        shortcuts.addView(body, dimensions(-1, -2));
        return body;
    }

    private void addFavoriteArrow(LinearLayout row, String icon, String description,
                                  boolean enabled, Runnable action) {
        Glyph arrow = iconButton(icon, description, action);
        arrow.setEnabled(enabled);
        arrow.setAlpha(enabled ? 1f : 0.35f);
        row.addView(arrow, dimensions(48, 48));
    }

    private void moveFavorite(LinearLayout shortcuts, int from, int to, Runnable refresh) {
        if (from == to || to < 0 || to >= favorites.size()) {
            return;
        }
        List<Favorite> ordered = new ArrayList<>(favorites.values());
        Favorite movedFavorite = ordered.remove(from);
        ordered.add(to, movedFavorite);
        saveFavoriteOrder(ordered);
        refresh.run();

        View moved = shortcuts.getChildAt(to);
        moved.post(() -> {
            android.graphics.Rect bounds = new android.graphics.Rect();
            moved.getDrawingRect(bounds);
            moved.requestRectangleOnScreen(bounds);
        });
        shortcuts.announceForAccessibility(movedFavorite.folder().name + ", posição " + (to + 1)
            + " de " + ordered.size());
    }

    private void saveFavoriteOrder(List<Favorite> ordered) {
        favorites.clear();
        for (Favorite favorite : ordered) {
            favorites.put(favorite.folder().uri, favorite);
        }
        saveFavorites();
    }

    private void openFavorite(Favorite favorite, AlertDialog dialog) {
        UriPermission grant = grantFor(favorite.tree);
        if (grant == null || !grant.isReadPermission()) {
            toast("Use o seletor de pastas do Android para autorizar essa pasta novamente.");
            return;
        }
        dialog.dismiss();
        if (favorite.tree.equals(tree)) {
            path.clear();
            path.addAll(copyPath(favorite.path));
            changeFolder();
        } else {
            switchTree(favorite.tree, favorite.path);
        }
    }

    private Crumb current() {
        return path.get(path.size() - 1);
    }

    private void goTo(int index) {
        if (index >= path.size() - 1) {
            return;
        }
        path.subList(index + 1, path.size()).clear();
        changeFolder();
    }

    private void changeFolder() {
        selected.clear();
        hideKeyboard();
        search.clearFocus();
        loading = true;
        search.setText("");
        refreshBreadcrumbs();
        load(true);
    }

    private void refreshBreadcrumbs() {
        currentTitle.setText(current().name);
        breadcrumbs.removeAllViews();
        for (int index = 0; index < path.size(); index++) {
            int position = index;
            boolean selected = index == path.size() - 1;
            String name = path.get(index).name;
            if (index > 0) {
                TextView divider = label("›", 16, colors.secondaryText, false);
                padding(divider, 4, 0, 4, 0);
                breadcrumbs.addView(divider);
            }
            if (selected) {
                TextView active = label(name, 13, colors.accent, true);
                active.setSingleLine(true);
                active.setMaxWidth(dp(190));
                active.setEllipsize(TextUtils.TruncateAt.END);
                padding(active, 8, 0, 0, 0);
                breadcrumbs.addView(active);
            } else {
                Button crumb = button(name, false, () -> goTo(position));
                crumb.setSingleLine(true);
                crumb.setEllipsize(TextUtils.TruncateAt.END);
                crumb.setMaxWidth(dp(165));
                breadcrumbs.addView(crumb, dimensions(-2, 44));
            }
        }
        breadcrumbScroll.post(() -> breadcrumbScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private void recordFavoriteAccess(Uri folder) {
        long accessedAt = System.currentTimeMillis();
        String documentId = DocumentsContract.getDocumentId(folder);
        boolean changed = false;
        for (Favorite favorite : favorites.values()) {
            Uri shortcut = favorite.folder().uri;
            if (folder.getAuthority().equals(shortcut.getAuthority())
                    && documentId.equals(DocumentsContract.getDocumentId(shortcut))) {
                favorite.lastAccessedAt = accessedAt;
                favorite.accessCount++;
                changed = true;
            }
        }
        if (changed) {
            saveFavorites();
        }
    }

    private void load() {
        load(false);
    }

    private void load(boolean recordAccess) {
        int version = ++listingVersion;
        Uri folder = current().uri;
        Uri root = path.get(0).uri;
        loading = true;
        loadFailed = false;
        canCreate = false;
        count.setText("Carregando…");
        updateActions();
        setMessage("", "", true);

        io.execute(() -> {
            try {
                Documents.Entry rootEntry = documents.read(root);
                Documents.Entry folderEntry = folder.equals(root) ? rootEntry : documents.read(folder);
                List<Documents.Entry> result = documents.children(folder);
                runOnUiThread(() -> {
                    if (closed || version != listingVersion) {
                        return;
                    }
                    if (recordAccess) {
                        recordFavoriteAccess(folder);
                    }
                    path.get(0).name = rootEntry.name;
                    current().name = folderEntry.name;
                    entries = result;
                    if (!selected.isEmpty()) {
                        LinkedHashSet<Uri> available = new LinkedHashSet<>();
                        for (Documents.Entry entry : result) {
                            if (!entry.folder()) {
                                available.add(entry.uri);
                            }
                        }
                        selected.retainAll(available);
                    }
                    canCreate = writable && folderEntry.supports(Document.FLAG_DIR_SUPPORTS_CREATE);
                    loading = false;
                    refreshBreadcrumbs();
                    showEntries();
                });
            } catch (IOException | RuntimeException failure) {
                Log.w("Pasta", "Could not list folder", failure);
                runOnUiThread(() -> {
                    if (closed || version != listingVersion) {
                        return;
                    }
                    loading = false;
                    loadFailed = true;
                    count.setText("Pasta indisponível");
                    updateActions();
                    setMessage("Não foi possível abrir a pasta",
                        "Tente novamente ou escolha outra pasta.", false);
                });
            }
        });
    }

    private void chooseSort() {
        dialogBuilder()
            .setTitle("Ordenar por")
            .setSingleChoiceItems(SORT_LABELS, sort, (dialog, which) -> {
                sort = which;
                preferences.edit().putInt("sort", sort).apply();
                sortButton.setText(SORT_LABELS[sort] + " ▾");
                sortButton.setContentDescription("Ordenar por " + SORT_LABELS[sort]);
                if (!loading && !loadFailed) {
                    showEntries();
                }
                dialog.dismiss();
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private void showEntries() {
        visible.clear();
        String term = normalized(query.trim());
        for (Documents.Entry entry : entries) {
            if (term.isEmpty() || normalized(entry.name).contains(term)) {
                visible.add(entry);
            }
        }

        Collator collator = nameCollator();
        Comparator<Documents.Entry> byName = (first, second) -> collator.compare(first.name, second.name);
        Comparator<Documents.Entry> order = Comparator.comparing(entry -> !entry.folder());
        if (sort == 1) {
            order = order.thenComparing(Comparator.comparingLong((Documents.Entry e) -> e.modified).reversed());
        } else if (sort == 2) {
            order = order.thenComparing(Comparator.comparingLong((Documents.Entry e) -> e.size).reversed());
        }
        visible.sort(order.thenComparing(byName));
        adapter.notifyDataSetChanged();
        int size = visible.size();
        count.setText(size == 1 ? "1 item" : size + " itens");
        if (size == 0) {
            if (term.isEmpty()) {
                setMessage("Pasta vazia", "Os arquivos e subpastas aparecerão aqui.", false);
            } else {
                setMessage("Nenhum resultado", "Experimente outro nome.", false);
            }
        } else {
            clearMessage();
            list.setVisibility(View.VISIBLE);
        }
        updateActions();
    }

    private static Collator nameCollator() {
        Collator collator = Collator.getInstance(PORTUGUESE);
        collator.setStrength(Collator.PRIMARY);
        return collator;
    }

    private String normalized(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(PORTUGUESE);
    }

    private void clearMessage() {
        if (content.getChildCount() > 1) {
            content.removeViewAt(1);
        }
    }

    private void setMessage(String title, String description, boolean showProgress) {
        clearMessage();
        list.setVisibility(View.INVISIBLE);
        LinearLayout message = column();
        message.setGravity(Gravity.CENTER);
        padding(message, 20, 12, 20, 12);
        if (showProgress) {
            ProgressBar progress = new ProgressBar(this);
            if (activeAccent.isCustom()) {
                progress.setIndeterminateTintList(ColorStateList.valueOf(colors.accent));
            }
            progress.setContentDescription("Carregando pasta");
            message.addView(progress, dimensions(38, 38));
        } else {
            message.addView(new Glyph(this, query.isEmpty() ? "folder" : "search",
                colors.accent, colors.tint, 18, 29), dimensions(58, 58));
            TextView headline = label(title, 19, colors.text, true);
            headline.setGravity(Gravity.CENTER);
            add(message, headline, -1, -2, 12);
            TextView detail = label(description, 14, colors.secondaryText, false);
            detail.setGravity(Gravity.CENTER);
            add(message, detail, -1, -2, 4);
            if (loadFailed) {
                add(message, button("Tentar novamente", false, this::load), -2, 48, 10);
            }
        }
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        content.addView(message, layout);
    }

    private void open(Documents.Entry entry) {
        if (entry.folder()) {
            path.add(new Crumb(entry.uri, entry.name));
            changeFolder();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(entry.uri, entry.mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException failure) {
            toast("Não foi possível abrir este tipo de arquivo.");
        }
    }

    private void share(Documents.Entry entry) {
        Intent intent = new Intent(Intent.ACTION_SEND).setType(entry.mime);
        intent.putExtra(Intent.EXTRA_STREAM, entry.uri);
        intent.setClipData(ClipData.newRawUri(entry.name, entry.uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, "Compartilhar arquivo"));
        } catch (ActivityNotFoundException | SecurityException failure) {
            toast("Não foi possível compartilhar o arquivo.");
        }
    }

    private void actions(Documents.Entry entry) {
        hideKeyboard();
        ArrayList<String> names = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        boolean normalFile = !entry.folder() && !entry.supports(Document.FLAG_VIRTUAL_DOCUMENT);
        if (entry.folder() && !working) {
            names.add(favorites.containsKey(entry.uri) ? "Remover dos favoritos" : "Adicionar aos favoritos");
            actions.add(() -> toggleFavorite(entry));
        }
        if (!entry.folder() && !working) {
            names.add("Selecionar arquivos");
            actions.add(() -> toggleSelection(entry));
            String extension = fileExtension(entry.name);
            boolean hasExtension = !extension.isEmpty();
            names.add(hasExtension ? "Selecionar mesma extensão" : "Selecionar arquivos sem extensão");
            actions.add(() -> selectMatchingExtension(entries, extension));
            if (hasExtension) {
                names.add("Selecionar arquivos com extensão");
                actions.add(() -> selectMatchingFiles(entries, item -> !fileExtension(item.name).isEmpty()));
            }
            if (!normalized(query.trim()).isEmpty()) {
                names.add(hasExtension ? "Selecionar resultados da mesma extensão"
                    : "Selecionar resultados sem extensão");
                actions.add(() -> selectMatchingExtension(visible, extension));
            }
        }
        if (normalFile) {
            names.add("Compartilhar");
            actions.add(() -> share(entry));
        }
        if (normalFile && writable && !working) {
            names.add("Copiar para outra pasta");
            actions.add(() -> startTransfer(entry, false));
        }
        if (writable && !working && Documents.canMove(entry)) {
            names.add("Mover para outra pasta");
            actions.add(() -> startTransfer(entry, true));
        }
        if (writable && !working && entry.supports(Document.FLAG_SUPPORTS_RENAME)) {
            names.add("Renomear");
            actions.add(() -> rename(entry));
        }
        if (writable && !working && entry.supports(Document.FLAG_SUPPORTS_DELETE)) {
            names.add("Excluir");
            actions.add(() -> confirmDelete(entry));
        }
        if (names.isEmpty()) {
            toast("Nenhuma ação adicional disponível.");
            return;
        }
        dialogBuilder().setTitle(entry.name)
            .setItems(names.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private void startTransfer(Documents.Entry entry, boolean move) {
        startTransfer(Collections.singletonList(entry), move);
    }

    private void startTransfer(List<Documents.Entry> entries, boolean move) {
        transfer = new Transfer(entries, current().uri, move);
        clearSelection();
        toast(move ? "Abra uma pasta de destino e toque em Mover aqui."
            : "Abra uma pasta de destino e toque em Colar.");
    }

    private boolean canPaste() {
        return transfer != null && canCreate && !working
            && (!transfer.move || !transfer.parent.equals(current().uri));
    }

    private void updateActions() {
        boolean selecting = !selected.isEmpty();
        boolean canChangeSelection = !loading && !loadFailed && !working;
        boolean hasSearchFiles = !normalized(query.trim()).isEmpty()
            && visible.stream().anyMatch(entry -> !entry.folder());
        int resultsActionVisibility = canChangeSelection && hasSearchFiles ? View.VISIBLE : View.GONE;
        selectSearchResults.setVisibility(resultsActionVisibility);
        searchSelectionCommands.setVisibility(resultsActionVisibility);
        folderOptions.setVisibility(selecting ? View.GONE : View.VISIBLE);
        selectionOptions.setVisibility(selecting ? View.VISIBLE : View.GONE);
        if (selecting) {
            boolean hasSelectedResults = canChangeSelection
                && visible.stream().anyMatch(entry -> !entry.folder() && selected.contains(entry.uri));
            deselectResultsInSelection.setEnabled(hasSelectedResults);
            deselectResultsInSelection.setAlpha(hasSelectedResults ? 1f : 0.48f);
            int size = selected.size();
            selectionCount.setText(size == 1 ? "1 arquivo selecionado" : size + " arquivos selecionados");
            selectAll.setEnabled(canChangeSelection
                && entries.stream().anyMatch(entry -> !entry.folder() && !selected.contains(entry.uri)));
            selectAll.setAlpha(selectAll.isEnabled() ? 1f : 0.48f);
            invertSelection.setEnabled(canChangeSelection);
            invertSelection.setAlpha(canChangeSelection ? 1f : 0.48f);
            List<Documents.Entry> items = selectedEntries();
            for (BatchAction action : BatchAction.values()) {
                Button button = selectionActions[action.ordinal()];
                button.setEnabled(writable && !loading && !working && !loadFailed
                    && items.size() == size && items.stream().allMatch(action::allows));
                button.setAlpha(button.isEnabled() ? 1f : 0.48f);
            }
        }

        newFolder.setEnabled(canCreate && !working);
        newFolder.setAlpha(newFolder.isEnabled() ? 1f : 0.48f);
        transferBar.removeAllViews();
        boolean showTransfer = transfer != null && !selecting;
        transferBar.setVisibility(showTransfer || batch != null ? View.VISIBLE : View.GONE);
        if (batch != null) {
            TextView progress = label("Processando " + batch.total + " arquivos…", 14, colors.text, true);
            progress.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            transferBar.addView(progress);
        } else if (showTransfer) {
            String description = transfer.sources.size() == 1 ? transfer.names.get(0)
                : transfer.sources.size() + " arquivos";
            TextView name = label(description, 14, colors.text, true);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            transferBar.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            Button paste = button(transfer.move ? "Mover aqui" : "Colar", false, this::paste);
            paste.setEnabled(canPaste());
            paste.setAlpha(paste.isEnabled() ? 1f : 0.48f);
            transferBar.addView(paste, dimensions(-2, 48));
            Glyph cancel = iconButton("close", transfer.move ? "Cancelar movimentação" : "Cancelar cópia", () -> {
                transfer = null;
                updateActions();
            });
            cancel.setEnabled(!working);
            transferBar.addView(cancel, dimensions(44, 48));
        }
    }

    private void createFolder() {
        Uri parent = current().uri;
        askName("Nova pasta", "", "Criar", name -> mutate(() -> {
            Uri created = documents.createFolder(parent, name);
            preferences.edit().putLong(folderCreationKey(created), System.currentTimeMillis()).apply();
        }, "Pasta criada.", "Não foi possível criar a pasta.", false));
    }

    private static String folderCreationKey(Uri folder) {
        Uri document = DocumentsContract.buildDocumentUri(folder.getAuthority(), DocumentsContract.getDocumentId(folder));
        return "folderCreatedAt:" + document;
    }

    private long folderCreationTime(Uri folder) {
        return preferences.getLong(folderCreationKey(folder), 0L);
    }

    private void rename(Documents.Entry entry) {
        askName("Renomear", entry.name, "Salvar", name -> {
            if (!entry.name.equals(name)) {
                mutate(() -> {
                    Uri renamed = documents.rename(entry.uri, name);
                    if (entry.folder()) {
                        String previousKey = folderCreationKey(entry.uri);
                        String renamedKey = folderCreationKey(renamed);
                        long createdAt = folderCreationTime(entry.uri);
                        if (createdAt > 0L && !previousKey.equals(renamedKey)) {
                            preferences.edit().remove(previousKey).putLong(renamedKey, createdAt).apply();
                        }
                    }
                }, "Item renomeado.", "Não foi possível renomear o item.", false);
            }
        });
    }

    private void confirmDelete(Documents.Entry entry) {
        String message = entry.folder()
            ? "Excluir “" + entry.name + "” e todo o conteúdo da pasta?"
            : "Excluir “" + entry.name + "”?";
        dialogBuilder().setTitle("Excluir item")
            .setMessage(message)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Excluir", (dialog, which) ->
                mutate(() -> {
                    documents.delete(entry.uri);
                    if (entry.folder()) {
                        preferences.edit().remove(folderCreationKey(entry.uri)).apply();
                    }
                }, "Item excluído.", "Não foi possível excluir o item.", false))
            .show();
    }

    private void paste() {
        if (!canPaste()) {
            return;
        }
        Transfer pending = transfer;
        Uri destination = current().uri;
        if (pending.sources.size() > 1) {
            startBatch(pending.move ? BatchAction.MOVE : BatchAction.COPY, pending, destination);
            return;
        }
        Uri source = pending.sources.get(0);
        if (pending.move) {
            mutate(() -> documents.move(source, pending.parent, destination),
                "Arquivo movido.", "Não foi possível mover o arquivo. Confira a origem e o destino.", true);
        } else {
            mutate(() -> documents.copy(documents.read(source), destination), "Arquivo copiado.",
                "Não foi possível copiar o arquivo. Confira a origem e o destino.", true);
        }
    }

    private void toggleSelection(Documents.Entry entry) {
        if (working || entry.folder()) {
            return;
        }
        hideKeyboard();
        if (!selected.remove(entry.uri)) {
            selected.add(entry.uri);
        }
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private void selectSearchResults() {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        selected.clear();
        selectFiles(visible);
    }

    private void deselectSearchResults() {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        for (Documents.Entry entry : visible) {
            if (!entry.folder()) {
                selected.remove(entry.uri);
            }
        }
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private void invertSearchResults() {
        invertFiles(visible);
    }

    private void invertFiles(List<Documents.Entry> items) {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        LinkedHashSet<Uri> inverted = new LinkedHashSet<>(selected);
        for (Documents.Entry entry : items) {
            if (!entry.folder()) {
                if (selected.contains(entry.uri)) {
                    inverted.remove(entry.uri);
                } else {
                    inverted.add(entry.uri);
                }
            }
        }
        selected.clear();
        selected.addAll(inverted);
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private void selectAllFiles() {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        selectFiles(entries);
    }

    private void showFileSelectionActions(Documents.Entry entry) {
        String extension = fileExtension(entry.name);
        boolean hasExtension = !extension.isEmpty();
        boolean hasMatchingSelection = hasSelectedExtension(entries, extension);

        hideKeyboard();
        List<String> options = new ArrayList<>();
        List<Runnable> commands = new ArrayList<>();
        options.add(selected.contains(entry.uri) ? "Desmarcar arquivo" : "Selecionar arquivo");
        commands.add(() -> toggleSelection(entry));
        if (hasMatchingSelection) {
            options.add(hasExtension ? "Desmarcar mesma extensão" : "Desmarcar arquivos sem extensão");
            commands.add(() -> deselectMatchingExtension(entries, extension));
        }
        boolean searching = !normalized(query.trim()).isEmpty();
        if (searching && hasSelectedExtension(visible, extension)) {
            options.add(hasExtension ? "Desmarcar resultados da mesma extensão"
                : "Desmarcar resultados sem extensão");
            commands.add(() -> deselectMatchingExtension(visible, extension));
        }
        options.add(hasExtension ? "Inverter mesma extensão" : "Inverter arquivos sem extensão");
        commands.add(() -> invertFiles(filesWithExtension(entries, extension)));
        if (searching) {
            options.add(hasExtension ? "Inverter resultados da mesma extensão"
                : "Inverter resultados sem extensão");
            commands.add(() -> invertFiles(filesWithExtension(visible, extension)));
        }

        dialogBuilder().setTitle(entry.name)
            .setItems(options.toArray(new String[0]), (dialog, index) -> commands.get(index).run())
            .setNegativeButton("Cancelar", null)
            .show();
    }

    private boolean hasSelectedExtension(List<Documents.Entry> items, String extension) {
        return items.stream().anyMatch(item -> selected.contains(item.uri) && matchesExtension(item, extension));
    }

    private void deselectMatchingExtension(List<Documents.Entry> items, String extension) {
        if (loading || loadFailed || working) {
            return;
        }
        for (Documents.Entry entry : items) {
            if (matchesExtension(entry, extension)) {
                selected.remove(entry.uri);
            }
        }
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private static boolean matchesExtension(Documents.Entry entry, String extension) {
        return !entry.folder() && extension.equalsIgnoreCase(fileExtension(entry.name));
    }

    private void selectMatchingExtension(List<Documents.Entry> items, String extension) {
        selectMatchingFiles(items, entry -> matchesExtension(entry, extension));
    }

    private void selectMatchingFiles(List<Documents.Entry> items, Predicate<Documents.Entry> matches) {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        selected.clear();
        selectFiles(items.stream().filter(matches).collect(Collectors.toList()));
    }

    private List<Documents.Entry> filesWithExtension(List<Documents.Entry> items, String extension) {
        return items.stream()
            .filter(entry -> matchesExtension(entry, extension))
            .collect(Collectors.toList());
    }

    private void selectFiles(List<Documents.Entry> items) {
        for (Documents.Entry entry : items) {
            if (!entry.folder()) {
                selected.add(entry.uri);
            }
        }
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private void invertSelection() {
        if (loading || loadFailed || working) {
            return;
        }
        hideKeyboard();
        LinkedHashSet<Uri> inverted = new LinkedHashSet<>();
        for (Documents.Entry entry : entries) {
            if (!entry.folder() && !selected.contains(entry.uri)) {
                inverted.add(entry.uri);
            }
        }
        selected.clear();
        selected.addAll(inverted);
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private void clearSelection() {
        selected.clear();
        adapter.notifyDataSetChanged();
        updateActions();
    }

    private List<Documents.Entry> selectedEntries() {
        ArrayList<Documents.Entry> items = new ArrayList<>();
        for (Documents.Entry entry : entries) {
            if (selected.contains(entry.uri)) {
                items.add(entry);
            }
        }
        return items;
    }

    private void applySelection(BatchAction action) {
        List<Documents.Entry> items = selectedEntries();
        if (working || loading || loadFailed || !writable || items.isEmpty()
                || items.size() != selected.size() || !items.stream().allMatch(action::allows)) {
            return;
        }
        if (action != BatchAction.DELETE) {
            startTransfer(items, action == BatchAction.MOVE);
            return;
        }
        if (items.size() == 1) {
            confirmDelete(items.get(0));
            return;
        }

        Transfer pending = new Transfer(items, current().uri, false);
        dialogBuilder().setTitle("Excluir " + items.size() + " arquivos?")
            .setMessage("Os arquivos selecionados serão excluídos permanentemente.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Excluir", (dialog, which) -> startBatch(action, pending, null))
            .show();
    }

    private void startBatch(BatchAction action, Transfer pending, Uri destination) {
        if (working) {
            return;
        }
        BatchJob job = new BatchJob(pending.sources.size(), action);
        job.listener = this::finishBatch;
        batch = job;
        working = true;
        if (action != BatchAction.DELETE) {
            transfer = null;
        }
        clearSelection();
        Documents repository = documents;
        Handler main = new Handler(Looper.getMainLooper());
        io.execute(() -> {
            ArrayList<String> failures = performBatch(repository, action, pending, destination);
            main.post(() -> job.finish(failures));
        });
    }

    private static ArrayList<String> performBatch(Documents repository, BatchAction action,
            Transfer pending, Uri destination) {
        ArrayList<String> failures = new ArrayList<>();
        for (int index = 0; index < pending.sources.size(); index++) {
            Uri source = pending.sources.get(index);
            try {
                Documents.Entry entry = repository.read(source);
                if (!action.allows(entry)) {
                    failures.add(pending.names.get(index) + " · operação indisponível");
                    continue;
                }
                switch (action) {
                    case COPY:
                        repository.copy(entry, destination);
                        break;
                    case MOVE:
                        repository.move(source, pending.parent, destination);
                        break;
                    case DELETE:
                        repository.delete(source);
                        break;
                }
            } catch (IOException | RuntimeException failure) {
                Log.w("Pasta", "Batch file operation failed", failure);
                String reason = failure instanceof Documents.MoveException
                    || failure instanceof Documents.IncompleteCopyException
                    ? failure.getMessage() : "não foi possível concluir";
                failures.add(pending.names.get(index) + " · " + reason);
            }
        }
        return failures;
    }

    private void finishBatch(BatchJob job) {
        job.listener = null;
        batch = null;
        working = false;
        load();
        int completed = job.total - job.failures.size();
        String summary = completed + " de " + job.total + " arquivos " + job.action.completed;
        if (job.failures.isEmpty()) {
            toast(summary + ".");
        } else {
            dialogBuilder().setTitle(summary)
                .setMessage(TextUtils.join("\n\n", job.failures))
                .setPositiveButton("OK", null)
                .show();
        }
    }

    private interface NameAction {
        void accept(String name);
    }

    private void askName(String title, String initial, String action, NameAction onConfirm) {
        EditText input = new EditText(this);
        styleAccentInput(input);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Nome");
        input.setText(initial);
        input.setSelection(initial.length());
        LinearLayout field = column();
        padding(field, 22, 4, 22, 0);
        field.addView(input, dimensions(-1, -2));
        AlertDialog dialog = dialogBuilder().setTitle(title).setView(field)
            .setNegativeButton("Cancelar", null).setPositiveButton(action, null).create();
        input.requestFocus();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty() || ".".equals(name) || "..".equals(name) || name.contains("/")) {
                input.setError("Digite um nome válido, sem barras.");
                return;
            }
            dialog.dismiss();
            onConfirm.accept(name);
        });
    }

    private interface Mutation {
        void run() throws IOException;
    }

    private void mutate(Mutation mutation, String success, String error, boolean clearTransfer) {
        if (working) {
            return;
        }
        working = true;
        updateActions();
        io.execute(() -> {
            String status = success;
            boolean completed = false;
            try {
                mutation.run();
                completed = true;
            } catch (IOException | RuntimeException failure) {
                Log.w("Pasta", "File operation failed", failure);
                if (failure instanceof Documents.MoveException) {
                    status = failure.getMessage();
                    completed = ((Documents.MoveException) failure).destinationWritten;
                } else {
                    status = failure instanceof Documents.IncompleteCopyException ? failure.getMessage() : error;
                }
            }
            String message = status;
            boolean transferFinished = completed && clearTransfer;
            runOnUiThread(() -> {
                if (closed) {
                    return;
                }
                working = false;
                if (transferFinished) {
                    transfer = null;
                }
                toast(message);
                load();
            });
        });
    }

    private static String fileExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 && dot < name.length() - 1 ? name.substring(dot + 1) : "";
    }

    private String fileInfo(Documents.Entry entry) {
        if (entry.folder()) {
            return "Pasta";
        }
        String extension = fileExtension(entry.name);
        String type = !extension.isEmpty() && extension.length() <= 7
            ? extension.toUpperCase(PORTUGUESE) : "Arquivo";
        if (entry.size >= 0) {
            return type + "  ·  " + android.text.format.Formatter.formatShortFileSize(this, entry.size);
        }
        return type;
    }

    private final class FileAdapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Documents.Entry getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            FileRow item;
            if (recycled instanceof FileRow) {
                item = (FileRow) recycled;
            } else {
                item = new FileRow();
            }
            item.bind(getItem(position));
            return item;
        }
    }

    private final class FileRow extends LinearLayout {
        private final Glyph icon;
        private final TextView title;
        private final TextView description;
        private final Glyph menu;
        private final LinearLayout card;

        FileRow() {
            super(MainActivity.this);
            padding(this, 0, 0, 0, 7);
            card = row();
            card.setMinimumHeight(dp(65));
            card.setBackground(clickable(colors.surface, 16, colors.text));
            padding(card, 11, 5, 4, 5);
            addView(card, dimensions(-1, -2));
            icon = new Glyph(MainActivity.this, "file", colors.accent, colors.tint, 12, 23);
            card.addView(icon, dimensions(40, 40));
            LinearLayout names = column();
            padding(names, 11, 0, 2, 0);
            title = label("", 15, colors.text, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            names.addView(title);
            description = label("", 12, colors.secondaryText, false);
            add(names, description, -1, -2, 3);
            card.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
            menu = iconButton("dots", "Mais opções", () -> {});
            card.addView(menu, dimensions(46, 48));
        }

        void bind(Documents.Entry entry) {
            boolean folder = entry.folder();
            boolean image = entry.mime.startsWith("image/");
            icon.setKind(folder ? "folder" : image ? "image" : "file");
            icon.setBackground(shape(folder ? colors.tint : image ? colors.imageTint : colors.fileTint, 12));
            title.setText(entry.name);
            description.setText(fileInfo(entry));
            boolean selecting = !selected.isEmpty();
            boolean checked = selected.contains(entry.uri);
            card.setBackground(clickable(checked ? colors.tint : colors.surface, 16, colors.text));
            card.setSelected(checked);
            String description = folder ? "Abrir pasta " : "Abrir arquivo ";
            if (selecting && !folder) {
                description = checked ? "Desmarcar arquivo " : "Selecionar arquivo ";
            }
            card.setContentDescription(description + entry.name);
            card.setFocusable(true);
            card.setOnClickListener(view -> {
                if (!selected.isEmpty() && !folder) {
                    toggleSelection(entry);
                } else {
                    open(entry);
                }
            });
            card.setOnLongClickListener(view -> {
                if (!folder && !selected.isEmpty() && !working) {
                    showFileSelectionActions(entry);
                } else if (!folder) {
                    toggleSelection(entry);
                } else if (selected.isEmpty()) {
                    actions(entry);
                }
                return true;
            });
            menu.setVisibility(selecting && folder ? View.INVISIBLE : View.VISIBLE);
            menu.setKind(selecting ? (checked ? "checked" : "unchecked") : "dots");
            menu.setContentDescription(selecting ? description + entry.name : "Opções de " + entry.name);
            menu.setOnClickListener(view -> {
                if (!selected.isEmpty()) {
                    toggleSelection(entry);
                } else {
                    actions(entry);
                }
            });
        }
    }

    private void hideKeyboard() {
        InputMethodManager input = getSystemService(InputMethodManager.class);
        if (input != null && screen != null) {
            input.hideSoftInputFromWindow(screen.getWindowToken(), 0);
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView label(String text, int size, int color, boolean prominent) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(prominent ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(this) {
            @Override
            public AlertDialog create() {
                AlertDialog dialog = super.create();
                if (activeAccent.isCustom()) {
                    dialog.setOnShowListener(ignored -> styleAccentDialog(dialog));
                }
                return dialog;
            }
        };
    }

    private void styleAccentDialog(AlertDialog dialog) {
        ColorStateList text = new ColorStateList(
            new int[][] {{-android.R.attr.state_enabled}, {}},
            new int[] {colors.secondaryText, colors.accent});
        for (int id : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button button = dialog.getButton(id);
            if (button != null) {
                button.setTextColor(text);
            }
        }
        ListView list = dialog.getListView();
        if (list != null && list.getChoiceMode() != ListView.CHOICE_MODE_NONE) {
            ColorStateList choices = accentWhenChecked(colors.secondaryText, colors.accent);
            for (int index = 0; index < list.getChildCount(); index++) {
                styleCheckMark(list.getChildAt(index), choices);
            }
            list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override public void onChildViewAdded(View parent, View child) { styleCheckMark(child, choices); }
                @Override public void onChildViewRemoved(View parent, View child) {}
            });
        }
    }

    private static void styleCheckMark(View view, ColorStateList tint) {
        if (view instanceof CheckedTextView) {
            ((CheckedTextView) view).setCheckMarkTintList(tint);
        }
    }

    private static ColorStateList accentWhenChecked(int unchecked, int checked) {
        return new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}}, new int[] {checked, unchecked});
    }

    private void styleAccentSwitch(Switch toggle) {
        if (activeAccent.isCustom()) {
            toggle.setThumbTintList(accentWhenChecked(colors.secondaryText, colors.accent));
            toggle.setTrackTintList(accentWhenChecked(blend(colors.surface, colors.secondaryText, 0.35f),
                blend(colors.surface, colors.accent, 0.45f)));
        }
    }

    private void styleAccentInput(EditText input) {
        if (activeAccent.isCustom()) {
            input.setHighlightColor((colors.accent & 0xFFFFFF) | 0x48000000);
            input.setBackgroundTintList(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}},
                new int[] {colors.accent, colors.secondaryText}));
            if (Build.VERSION.SDK_INT >= 29 && input.getTextCursorDrawable() != null) {
                input.getTextCursorDrawable().mutate().setTint(colors.accent);
            }
        }
    }

    private Button button(String text, boolean primary, Runnable action) {
        Button view = new Button(this);
        view.setText(text);
        view.setTextSize(primary ? 15 : 13);
        view.setTextColor(primary ? colors.onAccent : colors.accent);
        view.setAllCaps(false);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setElevation(0);
        view.setStateListAnimator(null);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        padding(view, 12, 0, 12, 0);
        RippleDrawable background = clickable(primary ? colors.buttonAccent : colors.tint, 13,
            primary ? colors.onAccent : colors.accent);
        if (primary && activeAccent.isCustom() && contrast(colors.buttonAccent, colors.tint) < 3f) {
            ((GradientDrawable) background.getDrawable(0)).setStroke(dp(1), colors.accent);
        }
        view.setBackground(background);
        view.setOnClickListener(clicked -> action.run());
        return view;
    }

    private Glyph iconButton(String kind, String description, Runnable action) {
        Glyph glyph = new Glyph(this, kind, colors.accent, Color.TRANSPARENT, 14, 23);
        glyph.setBackground(clickable(Color.TRANSPARENT, 14, colors.accent));
        glyph.setContentDescription(description);
        glyph.setFocusable(true);
        glyph.setOnClickListener(view -> action.run());
        return glyph;
    }

    GradientDrawable shape(int color, int radius) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(dp(radius));
        return result;
    }

    private RippleDrawable clickable(int fill, int radius, int ripple) {
        return new RippleDrawable(ColorStateList.valueOf((ripple & 0x00FFFFFF) | 0x24000000),
            shape(fill, radius), shape(Color.WHITE, radius));
    }

    private void padding(View view, int left, int top, int right, int bottom) {
        view.setPadding(dp(left), dp(top), dp(right), dp(bottom));
    }

    private LinearLayout.LayoutParams dimensions(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private void add(LinearLayout parent, View child, int width, int height, int marginTop) {
        LinearLayout.LayoutParams params = dimensions(width, height);
        params.topMargin = dp(marginTop);
        parent.addView(child, params);
    }
}
