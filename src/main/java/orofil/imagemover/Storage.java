package orofil.imagemover;

import javafx.scene.input.KeyCode;
import org.json.*;

import java.io.*;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

public class Storage {
    private static final String APPDATA = System.getenv("LOCALAPPDATA") + "\\image-mover\\";

    private static final String NAME_STORAGE = "data.json";
    private static final String NAME_PATHS_FOLDER = "paths\\";
    private static final String DEFAULT_PATHS_NAME = "default";
    private static final int MAX_RECENT = 10;

    public static final File FILE_STORAGE = new File(APPDATA + NAME_STORAGE);
    public static final File FOLDER_PATHS = new File(APPDATA + NAME_PATHS_FOLDER);

    /** Most recent first. */
    private static final List<File> recentFolders = new ArrayList<>();
    /** Names of the saved endPaths sets, most recent first. */
    private static final List<String> recentEndPaths = new ArrayList<>();

    public static String endPathsName = null;
    public static TreeMap<KeyCode, NamedFile> endPaths = new TreeMap<>();

    private static final Logger LOGGER = Logger.getLogger(Storage.class.getName());

    public static void initialize() {
        LOGGER.fine("Initializing settings");
        new File(APPDATA).mkdirs();

        recentFolders.clear();
        recentEndPaths.clear();

        if (FILE_STORAGE.exists()) {
            LOGGER.fine("Reading " + NAME_STORAGE);
            try {
                String json = new String(Files.readAllBytes(FILE_STORAGE.toPath()));
                JSONObject jsonObj = new JSONObject(json);

                JSONArray recentFoldersJson = jsonObj.optJSONArray("recentFolders");
                if (recentFoldersJson != null) {
                    for (int i = 0; i < recentFoldersJson.length() && recentFolders.size() < MAX_RECENT; i++) {
                        recentFolders.add(new File(recentFoldersJson.getString(i)));
                    }
                }

                JSONArray recentEndPathsJson = jsonObj.optJSONArray("recentEndPaths");
                if (recentEndPathsJson != null) {
                    for (int i = 0; i < recentEndPathsJson.length() && recentEndPaths.size() < MAX_RECENT; i++) {
                        recentEndPaths.add(recentEndPathsJson.getString(i));
                    }
                }
            } catch (IOException | JSONException e) {
                LOGGER.severe("Failed to read " + FILE_STORAGE + "\n" + e);
            }
        }

        if (FOLDER_PATHS.exists() && !recentEndPaths.isEmpty()) {
            readEndPaths(recentEndPaths.getFirst());
        }
    }

    public static List<File> getRecentFolders() {
        return List.copyOf(recentFolders);
    }

    public static List<String> getRecentEndPaths() {
        return List.copyOf(recentEndPaths);
    }

    /** Moves the folder to the front of the recent folders list and saves. */
    public static void addRecentFolder(File folder) {
        File absolute = folder.getAbsoluteFile();
        recentFolders.removeIf(f -> f.getAbsoluteFile().equals(absolute));
        recentFolders.addFirst(absolute);
        while (recentFolders.size() > MAX_RECENT) {
            recentFolders.removeLast();
        }
        save();
    }

    private static void addRecentEndPaths(String name) {
        recentEndPaths.remove(name);
        recentEndPaths.addFirst(name);
        while (recentEndPaths.size() > MAX_RECENT) {
            recentEndPaths.removeLast();
        }
        save();
    }

    /** Saves data.json (recent folders and recent endPaths sets). */
    public static void save() {
        JSONObject jsonObj = new JSONObject();
        JSONArray foldersJson = new JSONArray();
        for (File folder : recentFolders) {
            foldersJson.put(folder.getPath());
        }
        jsonObj.put("recentFolders", foldersJson);
        jsonObj.put("recentEndPaths", new JSONArray(recentEndPaths));

        new File(APPDATA).mkdirs();
        try (FileWriter writer = new FileWriter(FILE_STORAGE)) {
            writer.write(jsonObj.toString(4));
        } catch (IOException e) {
            LOGGER.warning("Failed to save " + FILE_STORAGE + "\n" + e);
        }
    }

    private static File endPathsFile(String name) {
        return new File(FOLDER_PATHS, name.replaceAll("[\\\\/:*?\"<>|]", "_") + ".json");
    }

    /** Saves the current endPaths under the current name (or "default" if it has none). */
    public static void saveEndPaths() {
        saveEndPaths(endPaths, endPathsName != null ? endPathsName : DEFAULT_PATHS_NAME);
    }

    public static void saveEndPaths(String name) {
        saveEndPaths(endPaths, name);
    }

    public static void saveEndPaths(Map<KeyCode, NamedFile> paths, String name) {
        LOGGER.fine("Saving paths as " + name);
        JSONArray jsonArray = new JSONArray();
        for (Map.Entry<KeyCode, NamedFile> entry : paths.entrySet()) {
            JSONObject jsonObj = new JSONObject();
            jsonObj.put("key", entry.getKey().getName());
            NamedFile target = entry.getValue();
            // getAbsolutePath would resolve a relative path against the working directory
            jsonObj.put("file", target.relative() ? target.file().getPath() : target.file().getAbsolutePath());
            jsonObj.put("relative", target.relative());
            jsonObj.put("name", entry.getValue().name());
            jsonArray.put(jsonObj);
        }

        FOLDER_PATHS.mkdirs();
        File target = endPathsFile(name);
        try (FileWriter writer = new FileWriter(target)) {
            writer.write(jsonArray.toString(4));
        } catch (IOException e) {
            LOGGER.warning("Failed to save " + target + "\n" + e);
            return;
        }

        endPathsName = name;
        addRecentEndPaths(name);
    }

    /**
     * Loads the named endPaths set and makes it the current and most recent one.
     * @return true if the set was loaded.
     */
    public static boolean readEndPaths(String name) {
        LOGGER.fine("Reading paths " + name);
        TreeMap<KeyCode, NamedFile> paths = new TreeMap<>();

        File source = endPathsFile(name);
        try {
            JSONArray jsonArray = new JSONArray(new String(Files.readAllBytes(source.toPath())));

            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject jsonObj = jsonArray.getJSONObject(i);

                KeyCode key = KeyCode.getKeyCode(jsonObj.getString("key"));
                if (key == null) {
                    LOGGER.warning("Unknown key " + jsonObj.getString("key") + " in " + source);
                    continue;
                }
                paths.put(key, new NamedFile(jsonObj.getString("name"), new File(jsonObj.getString("file")),
                        jsonObj.optBoolean("relative", false)));
            }
        } catch (IOException | JSONException e) {
            LOGGER.warning("Failed to read " + source + "\n" + e);
            return false;
        }

        endPathsName = name;
        endPaths = paths;
        addRecentEndPaths(name);
        return true;
    }
}
