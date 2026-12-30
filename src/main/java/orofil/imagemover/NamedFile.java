package orofil.imagemover;

import java.io.File;

/**
 * @param relative if true, {@code file} is relative and is resolved against the currently opened folder.
 */
public record NamedFile(String name, File file, boolean relative) {
    public NamedFile(String name, File file) {
        this(name, file, false);
    }

    public NamedFile(String name, String file) {
        this(name, new File(file), false);
    }

    /** @return the target folder; relative shortcuts are resolved against {@code currentFolder}. */
    public File resolve(File currentFolder) {
        return relative ? new File(currentFolder, file.getPath()) : file;
    }
}
