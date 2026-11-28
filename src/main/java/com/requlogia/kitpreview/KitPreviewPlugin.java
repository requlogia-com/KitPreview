package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.AdminMenus;
import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.menu.PreviewStyles;
import com.requlogia.kitpreview.provider.KitProviders;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.logging.Level;

public final class KitPreviewPlugin extends JavaPlugin {
    private PreviewMenus menus;
    private PreviewStyles styles;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        var stylePath = getDataFolder().toPath().resolve("previews.yml");
        if (!Files.exists(stylePath)) {
            saveResource("previews.yml", false);
        }
        styles = new PreviewStyles(stylePath);
        try {
            validateMainConfig();
            styles.reload();
        } catch (IOException | InvalidConfigurationException exception) {
            getLogger().log(Level.SEVERE, "Could not load KitPreview settings", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        var providers = new KitProviders(getServer().getPluginManager(), getLogger());
        menus = new PreviewMenus(this, providers, styles);
        var admin = new AdminMenus(this, providers, styles, menus);
        var handler = new KitPreviewCommand(this, menus, admin);
        var command = getCommand("kitpreview");
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }

    void reloadSettings() throws IOException, InvalidConfigurationException {
        validateMainConfig();
        styles.reload();
        reloadConfig();
        menus.closeAll();
    }

    private void validateMainConfig() throws IOException, InvalidConfigurationException {
        new YamlConfiguration().load(new File(getDataFolder(), "config.yml"));
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
    }
}
