package dev.skybloom;

import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Names of shows and points. A show's name becomes a file name when it is exported, so only
 * characters that mean nothing to any file system are allowed: a name can never lead out of a folder.
 */
public final class ShowNames {
    public static final int MAX_LENGTH = 32;
    public static final String RULE = "names are 1 to " + MAX_LENGTH + " of a-z, 0-9, _ and -, and start with a letter or digit";
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0," + (MAX_LENGTH - 1) + "}");
    /** Windows opens a device instead of a file for these, whatever the ending. */
    private static final Pattern DEVICE = Pattern.compile("con|prn|aux|nul|com[0-9]|lpt[0-9]");

    private ShowNames() {}

    public static boolean isName(String text) {
        return NAME.matcher(text).matches() && !DEVICE.matcher(text).matches();
    }

    /** @throws IllegalArgumentException if it is not a name */
    public static Path file(Path folder, String name) {
        if (!isName(name)) throw new IllegalArgumentException(RULE);
        return folder.resolve(name + ".json");
    }
}
