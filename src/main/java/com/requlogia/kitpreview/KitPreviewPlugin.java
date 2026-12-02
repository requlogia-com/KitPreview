package com.requlogia.kitpreview;

import com.requlogia.kitpreview.config.Messages;
import com.requlogia.kitpreview.menu.AdminMenus;
import com.requlogia.kitpreview.menu.AnvilTextInput;
import com.requlogia.kitpreview.menu.MenuView;
import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.menu.PreviewStyles;
import com.requlogia.kitpreview.provider.KitProviders;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;

public final class KitPreviewPlugin extends JavaPlugin {
    private PreviewMenus menus;
    private PreviewStyles styles;
    private volatile Messages messages;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Path stylePath = getDataFolder().toPath().resolve("previews.yml");
        if (!Files.exists(stylePath)) {
            saveResource("previews.yml", false);
        }
        styles = new PreviewStyles(stylePath);
        try {
            messages = loadMessages();
            styles.reload();
        } catch (IOException | InvalidConfigurationException exception) {
            getLogger().log(Level.SEVERE, "Could not load KitPreview settings", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        KitProviders providers = new KitProviders(getServer().getPluginManager(), getLogger());
        menus = new PreviewMenus(this, providers, styles);
        AdminMenus admin = new AdminMenus(this, providers, styles, menus);
        getServer().getPluginManager().registerEvents(MenuView.listener(this), this);
        AnvilTextInput.register(this);
        KitPreviewCommand handler = new KitPreviewCommand(this, menus, admin, providers);
        PluginCommand command = getCommand("kitpreview");
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }

    void reloadSettings() throws IOException, InvalidConfigurationException {
        Messages updatedMessages = loadMessages();
        styles.reload();
        reloadConfig();
        messages = updatedMessages;
        AnvilTextInput.clearChatSessions();
        menus.closeAll(false);
    }

    private Messages loadMessages() throws IOException, InvalidConfigurationException {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.load(new File(getDataFolder(), "config.yml"));
        return Messages.load(this, configuration.getString("language", "en"));
    }

    public Messages messages() {
        return messages;
    }

    @Override
    public void onDisable() {
        AnvilTextInput.clearChatSessions();
        if (menus != null) {
            menus.closeAll(true);
        }
    }
}
