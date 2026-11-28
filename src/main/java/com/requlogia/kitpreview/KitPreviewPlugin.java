package com.requlogia.kitpreview;

import com.requlogia.kitpreview.menu.PreviewMenus;
import com.requlogia.kitpreview.provider.KitProviders;
import org.bukkit.plugin.java.JavaPlugin;

public final class KitPreviewPlugin extends JavaPlugin {
    private PreviewMenus menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        var providers = new KitProviders(getServer().getPluginManager(), getLogger());
        menus = new PreviewMenus(this, providers);
        var handler = new KitPreviewCommand(menus);
        var command = getCommand("kitpreview");
        command.setExecutor(handler);
        command.setTabCompleter(handler);
    }

    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
    }
}
