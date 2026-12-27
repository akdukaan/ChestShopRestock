package com.birdflop.chestshoprestock;

import com.Acrobot.ChestShop.Signs.ChestShopSign;
import com.Acrobot.ChestShop.Utils.ItemUtil;
import com.Acrobot.ChestShop.Utils.uBlock;
import org.bukkit.Location;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class CommandRestock implements TabExecutor {

    @Override
    public boolean onCommand(@NotNull CommandSender commandSender, @NotNull Command command, @NotNull String s, @NotNull String[] args) {
        if (!(commandSender instanceof Player)) {
            Lang.sendMessage(commandSender, Lang.COMMAND_PLAYERS_ONLY);
            return true;
        }
        Player player = (Player) commandSender;
        if (!player.hasPermission("chestshoprestock.command.restock")) {
            Lang.sendMessage(player, Lang.COMMAND_NO_PERMISSION);
            return true;
        }
        if (args.length > 1) return false;

        boolean restocked = false;
        if (args.length == 1 && args[0].equalsIgnoreCase("hand")) {
            restocked = moveStack(player, player.getInventory().getHeldItemSlot());
        } else if (args.length == 0 || args[0].equalsIgnoreCase("inventory")) {
            int slots = player.getInventory().getStorageContents().length;
            for (int i = 0; i < slots; i++) {
                restocked |= moveStack(player, i);
            }
        } else {
            return false;
        }

        if (!restocked) {
            Lang.sendMessage(player, Lang.NOTHING_TO_RESTOCK);
            return true;
        }
        Lang.sendMessage(player, Lang.RESTOCK_SUCCESS);
        return true;
    }

    /**
     * Moves a stack from the player's inventory into their matching shops
     * @return true if at least one item was moved
     */
    public boolean moveStack(Player player, int inventoryIndex) {
        // Check that an ItemStack exists at the location
        PlayerInventory playerInventory = player.getInventory();
        ItemStack[] storage = playerInventory.getStorageContents();
        ItemStack content = storage[inventoryIndex];
        if (content == null) return false;

        // Verify that this item can be on signs
        String itemName;
        try {
            itemName = ItemUtil.getSignName(content);
        } catch (IllegalArgumentException ignored) {
            return false;
        }

        String playerUuid = player.getUniqueId().toString();
        ArrayList<Location> locations = ChestShopRestock.database.getLocations(playerUuid, itemName);

        int amountBefore = content.getAmount();

        // Move the stack to whatever chestshop it can find
        for (Location location : locations) {
            Container container = getContainer(location, player, itemName);
            if (container != null) {
                HookCoreProtect.logTransaction(player, container.getLocation());
                HashMap<Integer, ItemStack> couldntStore = container.getInventory().addItem(content);
                content = couldntStore.get(0);
                storage[inventoryIndex] = content;
                playerInventory.setStorageContents(storage);
                // Everything was stored, so don't offer the same items to the next shop
                if (content == null) return true;
            }
        }
        return content.getAmount() < amountBefore;
    }

    /**
     *
     * @param location get the container that has a shop sign at this location
     * @param player verify that the shop is owned by them and check their permission to see if we should load chunks
     * @param itemName verify that the shop still sells this item
     * @return The container of the shop block
     */
    @Nullable
    public Container getContainer(Location location, Player player, String itemName) {
        if (!isChunkLoaded(location)) {
            if (player == null) return null;
            if (player.hasPermission("chestshoprestock.command.restock.loadchunks")) {
                location.getChunk().load(false);
            }
            if (!isChunkLoaded(location)) return null;
        }
        Block block = location.getWorld().getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        if (player != null) {
            BlockState state = block.getState();
            if (!(state instanceof Sign)) return null;
            Sign sign = (Sign) state;
            if (!ChestShopSign.isOwner(player, sign)) return null;
            if (!ChestShopSign.getPrice(sign).contains("B") || !ChestShopSign.getItem(sign).equals(itemName)) return null;
            if (player.hasPermission("chestshoprestock.command.restock.loadchunks")) {
                loadConnectedContainer(sign);
            }
        }

        return uBlock.findConnectedContainer(block);
    }

    // Location#isChunkLoaded only exists on Paper
    private static boolean isChunkLoaded(Location location) {
        return location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /**
     * Assures that the chest connected to the sign will be loaded
     * @param sign a loaded Sign
     */
    public void loadConnectedContainer(Sign sign) {
        BlockFace signFace = null;
        BlockData data = sign.getBlockData();
        if (data instanceof WallSign) {
            signFace = ((WallSign) data).getFacing().getOppositeFace();
        }
        Location location = sign.getLocation();

        if (signFace != null) {
            Block faceBlock = location.clone().add(signFace.getModX(), signFace.getModY(), signFace.getModZ()).getBlock();
            faceBlock.getChunk().load(false);
            if (uBlock.couldBeShopContainer(faceBlock)) return;
        }

        for (BlockFace bf : uBlock.SHOP_FACES) {
            if (bf != signFace) {
                Block faceBlock = location.clone().add(bf.getModX(), bf.getModY(), bf.getModZ()).getBlock();
                faceBlock.getChunk().load(false);
                if (uBlock.couldBeShopContainer(faceBlock)) return;
            }
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender commandSender, @NotNull Command command, @NotNull String s, @NotNull String[] args) {
        List<String> list = new ArrayList<>();
        if (args.length == 1) {
            Set<String> argOptions = Set.of("hand", "inventory");
            return StringUtil.copyPartialMatches(args[0], argOptions, list);
        }
        return list;
    }
}
