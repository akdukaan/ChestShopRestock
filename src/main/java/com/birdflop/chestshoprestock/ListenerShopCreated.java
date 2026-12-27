package com.birdflop.chestshoprestock;

import com.Acrobot.ChestShop.Database.Account;
import com.Acrobot.ChestShop.Events.ShopCreatedEvent;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class ListenerShopCreated implements Listener {

    @EventHandler
    public void onShopCreated(ShopCreatedEvent event) {
        Location loc = event.getSign().getLocation();
        String world = loc.getWorld().getName();
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        String price = event.getSignLine((short) 2);
        if (!price.contains("B")) {
            // An existing sign may have been edited so that it no longer sells anything
            ChestShopRestock.database.removeEntry(world, x, y, z);
            ListenerTransaction.clearCache();
            return;
        }
        // The shop may have been created for someone else
        Account owner = event.getOwnerAccount();
        String player = (owner != null ? owner.getUuid() : event.getPlayer().getUniqueId()).toString();
        String item = event.getSignLine((short) 3);
        ChestShopRestock.database.addEntry(player, item, world, x, y, z);
    }
}
