package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.AdminMenus;
import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.menu.PreviewStyles;
import com.requlogia.kitpreview.provider.KitProviders;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.plugin.java.JavaPlugin;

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
            styles.reload();
        } catch (IOException | InvalidConfigurationException exception) {
            getLogger().log(Level.SEVERE, "Could not load previews.yml", exception);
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
        styles.reload();
        reloadConfig();
        menus.closeAll();
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
    }
}
