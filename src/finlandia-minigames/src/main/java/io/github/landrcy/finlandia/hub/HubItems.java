package io.github.landrcy.finlandia.hub;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/**
 * Factory and tag recognizer for Finlandia Hub & Waiting Lobby hotbar items
 * (the Game Selector Nether Star, the Lobby Start Star, Kit/Team selector, and Return-to-Hub bed).
 */
public final class HubItems {

    public static final String TAG_KEY = "finlandia_item";
    public static final String ID_GAME_MENU = "game_menu";
    public static final String ID_START_GAME = "start_game";
    public static final String ID_GAME_CONFIG = "game_config";
    public static final String ID_RETURN_HUB = "return_hub";

    private HubItems() {}

    public static ItemStack createGameMenuStar() {
        return tagged(
                Items.NETHER_STAR,
                ID_GAME_MENU,
                Component.literal("★ Game Selector").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true))
                        .append(Component.literal(" (Right Click)").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))),
                List.of(
                        Component.literal("Warp to Bed Wars or authentic Realms maps:").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)),
                        Component.literal("Makers Wars II, Arbalist, Island Fall & Beaconators!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA))
                )
        );
    }

    public static ItemStack createStartMatchStar(String gameName) {
        return tagged(
                Items.NETHER_STAR,
                ID_START_GAME,
                Component.literal("★ Start " + gameName).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GREEN).withBold(true))
                        .append(Component.literal(" (Right Click)").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))),
                List.of(
                        Component.literal("Right-click this star to launch the match!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW))
                )
        );
    }

    public static ItemStack createConfigItem(Item icon, String title, String subtitle) {
        return tagged(
                icon,
                ID_GAME_CONFIG,
                Component.literal(title).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA).withBold(true))
                        .append(Component.literal(" (Right Click)").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))),
                List.of(Component.literal(subtitle).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)))
        );
    }

    public static ItemStack createReturnHubBed() {
        return tagged(
                Items.BED.red(),
                ID_RETURN_HUB,
                Component.literal("Return to Hub").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED).withBold(true))
                        .append(Component.literal(" (Right Click)").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))),
                List.of(Component.literal("Exit this game and warp back to • finlandia • Hub")
                        .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)))
        );
    }

    public static void giveHubHotbar(ServerPlayer player) {
        player.getInventory().setItem(4, createGameMenuStar());
        player.containerMenu.broadcastChanges();
    }

    public static void giveWaitingLobbyHotbar(ServerPlayer player, String gameName, ItemStack optionalConfigItem) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, createStartMatchStar(gameName));
        if (optionalConfigItem != null && !optionalConfigItem.isEmpty()) {
            player.getInventory().setItem(2, optionalConfigItem);
        }
        player.getInventory().setItem(4, createGameMenuStar());
        player.getInventory().setItem(8, createReturnHubBed());
        player.containerMenu.broadcastChanges();
    }

    public static String getItemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) {
            return "";
        }
        return data.copyTag().getStringOr(TAG_KEY, "");
    }

    public static ItemStack tagged(Item item, String id, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(item, 1);
        stack.set(DataComponents.CUSTOM_NAME, name);
        if (!lore.isEmpty()) {
            stack.set(DataComponents.LORE, new ItemLore(lore));
        }
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_KEY, id);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        return stack;
    }
}
