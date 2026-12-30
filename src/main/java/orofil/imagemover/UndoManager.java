package orofil.imagemover;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Stack;
import java.util.logging.Logger;

public class UndoManager {
    private Stack<ChangeEvent> history;

    private static final Logger LOGGER = Logger.getLogger(UndoManager.class.getName());

    public UndoManager() {
        history = new Stack<>();
    }

    public void event(File startFile, File endFile, ChangeEventType type) {
        history.add(new ChangeEvent(startFile, endFile, type));
    }

    public void undo() {
        ChangeEvent event = history.pop();
        // TODO DELETE type
        try {
            Files.move(event.endFile.toPath(), event.startFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
//            LOGGER.info("Successfully moved file " + currentFile.toPath() + " to " + endFile + fileType);
            // TODO loggers
        } catch (IOException ex) {
//            LOGGER.warning("Failed to move file " + currentFile.toPath() + " to " + endFile + fileType);
        }
    }


    public static class ChangeEvent {
        File startFile;
        File endFile;
        ChangeEventType type;

        public ChangeEvent(File startFile, File endFile, ChangeEventType type) {
            this.startFile = startFile;
            this.endFile = endFile;
            this.type = type;
        }
    }

    public enum ChangeEventType {
        MOVE,
        DELETE
    }
}