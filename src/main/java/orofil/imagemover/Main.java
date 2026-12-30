package orofil.imagemover;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.DecimalFormat;
import java.util.*;
import java.util.logging.Logger;

public class Main extends Application {
    static final int WIDTH = 800;
    static final int HEIGHT = 850;
    static final int TOPBAR = 20;

    static final double INPUT_DELAY = 0.5;

    static final String[] validTypes = new String[] {
            ".jpg",
            ".jpeg",
            ".png",
            ".gif"
    };

    static File[] files;
    static int index;
    File currentFile;
    File currentFolder;

    Stage stage;
    BorderPane bp;
    ImageView im;
    VBox vBoxRight;
    Label lbShortcuts;
    Label statsLabel;

    Timeline nextImageTimer;

    DecimalFormat df = new DecimalFormat("0.00");

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());
    
    @Override
    public void start(Stage stage) {
        Storage.initialize();

        this.stage = stage;
        this.stage.setTitle("Image Mover");

        MenuItem folderOpen = new MenuItem("Open");
        folderOpen.setOnAction(ev -> openFolderChooser());

        Menu folderRecent = new Menu("Open Recent");
        folderRecent.setOnShowing(ev -> {
            folderRecent.getItems().clear();
            for (File folder : Storage.getRecentFolders()) {
                MenuItem item = new MenuItem(folder.getPath());
                item.setOnAction(e -> openFolder(folder));
                folderRecent.getItems().add(item);
            }
            if (folderRecent.getItems().isEmpty()) {
                MenuItem none = new MenuItem("(none)");
                none.setDisable(true);
                folderRecent.getItems().add(none);
            }
        });
        // Needs an item to be openable the first time
        folderRecent.getItems().add(new MenuItem());

        Menu menuFile = new Menu("Folder");
        menuFile.getItems().addAll(folderOpen, folderRecent);

        MenuItem shortcutAdd = new MenuItem("Add");
        shortcutAdd.setOnAction(ev -> addShortcut());
        Menu shortcutOpen = new Menu("Open Preset");
        shortcutOpen.setOnShowing(ev -> {
            shortcutOpen.getItems().clear();
            for (String name : Storage.getRecentEndPaths()) {
                MenuItem item = new MenuItem(name);
                item.setOnAction(e -> {
                    if (Storage.readEndPaths(name)) refreshShortcuts();
                });
                shortcutOpen.getItems().add(item);
            }
            if (shortcutOpen.getItems().isEmpty()) {
                MenuItem none = new MenuItem("(none)");
                none.setDisable(true);
                shortcutOpen.getItems().add(none);
            }
        });
        shortcutOpen.getItems().add(new MenuItem());
        MenuItem shortcutSave = new MenuItem("Save Preset");
        shortcutSave.setOnAction(ev -> Storage.saveEndPaths());
        MenuItem shortcutSaveAs = new MenuItem("Save Preset As");
        shortcutSaveAs.setOnAction(ev -> {
            TextInputDialog dialog = new TextInputDialog(Storage.endPathsName);
            dialog.setTitle("Save Preset As");
            dialog.setHeaderText(null);
            dialog.setContentText("Name:");
            dialog.showAndWait().filter(n -> !n.isBlank()).ifPresent(n -> Storage.saveEndPaths(n.trim()));
        });
        MenuItem shortcutClear = new MenuItem("Clear Shortcuts");

        Menu menuShortcuts = new Menu("Shortcuts");
        menuShortcuts.getItems().addAll(shortcutAdd, new SeparatorMenuItem(), shortcutOpen, shortcutSave, shortcutSaveAs, shortcutClear);

        MenuBar menuBar = new MenuBar(menuFile, menuShortcuts);


        // When no folder loaded, show button to load the recent one or open the folder chooser
        Button btnOpenCenter = new Button();
        List<File> recent = Storage.getRecentFolders();
        if (!recent.isEmpty()) {
            btnOpenCenter.setText("Open latest folder:\n" + recent.getFirst().getPath());
            btnOpenCenter.setOnAction(e -> openFolder(recent.getFirst()));
        } else {
            btnOpenCenter.setText("Select a folder to start");
            btnOpenCenter.setOnAction(e -> openFolderChooser());
        }
        btnOpenCenter.setTextAlignment(TextAlignment.CENTER);


        lbShortcuts = new Label();
        lbShortcuts.setMinWidth(140);
        refreshShortcuts();

        statsLabel = new Label();
        vBoxRight = new VBox(statsLabel, new Separator(), lbShortcuts);

        im = new ImageView();
        im.setPreserveRatio(true);
        im.setFitWidth(660);
        im.setFitHeight(HEIGHT - TOPBAR);

        bp = new BorderPane();
        bp.setTop(menuBar);
        bp.setCenter(btnOpenCenter);
        bp.setRight(vBoxRight);

        nextImageTimer = new Timeline(new KeyFrame(Duration.seconds(INPUT_DELAY)));


        Scene scene = new Scene(bp, WIDTH, HEIGHT);
        stage.setScene(scene);
        stage.show();

        im.requestFocus();
        scene.setOnKeyPressed(e -> {
            if (nextImageTimer.getStatus() != Animation.Status.STOPPED) {
                LOGGER.info("Tried to press button before 1 second");
                return;
            }

            if (e.getCode() == KeyCode.ENTER) {
                switchImage(1, stage);
                LOGGER.info("Skipped file");
                return;
            }

            if (e.getCode() == KeyCode.DELETE) {
                nextImageTimer.play();
                boolean deleted = currentFile.delete();
                if (deleted) {
                    LOGGER.info("Successfully deleted file " + currentFile.toPath());
                    if (switchImage(1, stage)) stage.close();
                } else {
                    LOGGER.warning("Failed to delete file " + currentFile.toPath());
                }
                return;
            }

            if (!Storage.endPaths.containsKey(e.getCode())) return;
            // Resolve a relative path based on the current folder
            File endPath = Storage.endPaths.get(e.getCode()).resolve(currentFolder);
            if (endPath != null) {
                // Make sure the file doesn't already exist
                String fileName = currentFile.getName().substring(0, currentFile.getName().lastIndexOf('.'));
                String fileType = currentFile.getName().substring(currentFile.getName().lastIndexOf('.'));
                StringBuilder endFile = new StringBuilder(endPath + "/" + fileName);
                int i = 1;
                while (new File(endFile + fileType).exists()) {
                    if (i > 1) {
                        endFile.delete(endFile.lastIndexOf(" ("), endFile.length());
                    }
                    endFile.append(" (").append(i).append(") ");
                    i++;
                }

                try {
                    Files.createDirectories(endPath.toPath());
                    Files.move(currentFile.toPath(), Paths.get(endFile + fileType), StandardCopyOption.REPLACE_EXISTING);
                    LOGGER.info("Successfully moved file " + currentFile.toPath() + " to " + endFile + fileType);
                    nextImageTimer.play();
                    if (switchImage(1, stage)) stage.close();
                } catch (IOException ex) {
                    LOGGER.warning("Failed to move file " + currentFile.toPath() + " to " + endFile + fileType);
                }
            }
        });
    }

    public static void main(String[] args) {
        launch();

        // TODO see how to use args in JavaFX
//        if (args.length > 0) {
//            File folder = new File(args[0]);
//            if (folder.exists() && folder.isDirectory()) {
//                openFolder(folder);
//            }
//        }
    }

    private void addShortcut() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Shortcut");
        DialogPane dp = dialog.getDialogPane();

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        ComboBox<KeyCode> cbKey = new ComboBox<>();
        cbKey.getItems().addAll(KeyCode.values());
        cbKey.setPrefWidth(250);

        TextField nameField = new TextField();
        TextField pathField = new TextField();
        Button browseBtn = new Button("Browse");
        DirectoryChooser dc = new DirectoryChooser();
        browseBtn.setOnAction(b -> {
            File f = dc.showDialog(stage);
            if (f != null) pathField.setText(f.getAbsolutePath());
        });

        grid.add(new Label("Key:"), 0, 0);
        grid.add(cbKey, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Folder:"), 0, 2);
        grid.add(pathField, 1, 2);
        grid.add(browseBtn, 2, 2);

        // When checked, pathField is a path relative to the opened folder
        CheckBox cbRelative = new CheckBox("Relative to current folder");
        browseBtn.disableProperty().bind(cbRelative.selectedProperty());
        grid.add(cbRelative, 1, 3);

        Label lbError = new Label();
        lbError.setStyle("-fx-text-fill: red;");
        lbError.setVisible(false);
        lbError.setManaged(false);
        grid.add(lbError, 1, 4);

        dp.setContent(grid);
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Keep the dialog open when the input is invalid
        dp.lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, ev -> {
            String path = pathField.getText();
            boolean invalid = cbRelative.isSelected() && path != null && new File(path.trim()).isAbsolute();
            lbError.setText("Enter a relative path (no slashes)");
            lbError.setVisible(invalid);
            lbError.setManaged(invalid);
            if (invalid) {
                ev.consume();
                dp.getScene().getWindow().sizeToScene();
            }
        });

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            KeyCode key = cbKey.getValue();
            String name = nameField.getText();
            String path = pathField.getText();
            if (key != null && name != null && !name.isBlank() && path != null && !path.isBlank()) {
                Storage.endPaths.put(key, new NamedFile(name, new File(path.trim()), cbRelative.isSelected()));
                refreshShortcuts();
            }
        }
    }

    private void refreshShortcuts() {
        StringBuilder text = new StringBuilder("DELETE : DELETE\n");
        text.append("ENTER : SKIP\n");
        for (Map.Entry<KeyCode, NamedFile> entry : Storage.endPaths.entrySet()) {
            text.append(entry.getKey().getName());
            text.append(" : ");
            text.append(entry.getValue().name());
            text.append("\n");
        }
        lbShortcuts.setText(text.toString());
    }

    void openFolderChooser() {
        File folder = new DirectoryChooser().showDialog(stage);
        if (folder != null) openFolder(folder);
    }

    void openFolder(File folder) {
        currentFolder = folder;
        bp.setCenter(im);
        files = FileHandler.listFiles(folder, validTypes);
        index = -1;
        Storage.addRecentFolder(folder);

        stage.setTitle("Image Mover | Images in " + folder); // TODO this is being overridden in switchImage
        switchImage(1, stage);
    }

    /**
     * @return true if all the images in the folder have been iterated over.
     */
    private boolean switchImage(int change, Stage stage) {
        try {
            index = Math.clamp(index + change, 0, files.length);
            if (index == files.length) {
                return true;
            }
            currentFile = files[index];

            im.setImage(new Image(currentFile.toURI().toURL().toExternalForm()));
            stage.setTitle("Image Mover | " + currentFile.getPath());
            statsLabel.setText(index + "/" + files.length + " : " + df.format(100 * index / (double) files.length) + " %");

            return false;
        } catch (MalformedURLException ex) {
            LOGGER.warning("Failed to switch to image " + currentFile);
        }
        return false;
    }
}
