package dev.watercurrent;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Each player's own water colour. Saved in config/watercurrent-color.properties. */
public final class WaterColor {
    public static volatile boolean custom = false;
    public static volatile int rgb = 0x3F76E4;
    /** 1 = normal, 0 = invisible water. */
    public static volatile float opacity = 1f;

    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("watercurrent-color.properties");

    static void load() {
        if (!Files.exists(FILE)) return;
        try (Reader in = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(in);
            custom = Boolean.parseBoolean(p.getProperty("custom", "false"));
            rgb = Integer.parseInt(p.getProperty("rgb", "4159204"));
            opacity = Float.parseFloat(p.getProperty("opacity", "1"));
        } catch (IOException | NumberFormatException e) {
            custom = false;
            opacity = 1f;
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("custom", Boolean.toString(custom));
        p.setProperty("rgb", Integer.toString(rgb));
        p.setProperty("opacity", Float.toString(opacity));
        try (Writer out = Files.newBufferedWriter(FILE)) {
            p.store(out, "Water Current");
        } catch (IOException ignored) {
            // the colour still applies until the game closes
        }
    }
}
