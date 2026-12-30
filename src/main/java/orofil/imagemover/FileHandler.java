package orofil.imagemover;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Objects;
import java.util.logging.Logger;

public class FileHandler {
    private static final Logger LOGGER = Logger.getLogger(FileHandler.class.getName());

    public static File[] listFiles(File dir, String[] types, FileSorting sorting, FileOrder order) {
        File[] files = dir.listFiles();
        if (files == null) return null;

        if (sorting == null) sorting = FileSorting.NAME;
        if (order == null) order = FileOrder.ASCENDING;

        //
        if (types != null) {
            files = Arrays.stream(files).filter(f ->
                    !Files.isDirectory(f.toPath()) && Arrays.stream(types).anyMatch(f.getName().toLowerCase()::endsWith))
                    .toArray(File[]::new);
        }

        if (sorting == FileSorting.DATE_MODIFIED) {
            if (order == FileOrder.ASCENDING) {
                Arrays.sort(files, Comparator.comparingLong(File::lastModified));
            } else {
                Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
            }
        } else {
            if (order == FileOrder.DESCENDING) {
                Collections.reverse(Arrays.asList(files));
            }
        }

        return files;
    }

    public static File[] listFiles(File dir, FileSorting sorting, FileOrder order) {
        return listFiles(dir, null, sorting, order);
    }

    public static File[] listFiles(File dir, String[] types) {
        return listFiles(dir, types, null, null);
    }

    public static File[] listFiles(File dir) {
        return listFiles(dir, null, null, null);
    }

    public enum FileSorting {
        NAME,
        DATE_MODIFIED
    }

    public enum FileOrder {
        ASCENDING,
        DESCENDING
    }
}
