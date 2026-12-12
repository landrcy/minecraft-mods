package com.starkarmory.block;

import com.starkarmory.registry.ModBlockEntities;
import com.starkarmory.registry.ModSounds;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Stores a displayed Iron Man suit (Mark 46 4-piece set or Mark 50/85 Arc Housing)
 * plus optional Hall of Armor glass showcase toggle, synced cleanly to clients for 3D rendering.
 */
public class SuitDisplayStandBlockEntity extends BlockEntity {
    private SuitType displayedSuit = SuitType.NONE;
    private final ItemStack[] storedArmor = new ItemStack[] {
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY
    }; // 0=HEAD, 1=CHEST, 2=LEGS, 3=FEET
    private boolean glassCase = true;

    public SuitDisplayStandBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUIT_DISPLAY_STAND.get(), pos, state);
    }

    public SuitType getDisplayedSuit() {
        return displayedSuit;
    }

    public boolean hasGlassCase() {
        return glassCase;
    }

    public void toggleGlassCase(Player player) {
        this.glassCase = !this.glassCase;
        markUpdated();
        if (this.level != null) {
            this.level.playSound(null, this.worldPosition, ModSounds.FACEPLATE_OPEN.get(), SoundSource.BLOCKS, 0.7f, this.glassCase ? 1.15f : 0.85f);
        }
        player.sendOverlayMessage(Component.literal("Hall of Armor Glass Case: " + (glassCase ? "ON" : "OFF"))
                .withStyle(ChatFormatting.AQUA));
    }

    public void swapSuitWithPlayer(Player player) {
        SuitType playerSuit = SuitType.detectEquipped(player);
        if (displayedSuit == SuitType.NONE) {
            if (playerSuit == SuitType.NONE) {
                player.sendOverlayMessage(Component.literal("Equip Mark 46, Mark 50, or Mark 85 to place it on this Display Stand.")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            // Move player's suit onto stand
            storeFromPlayer(player, playerSuit);
            markUpdated();
            if (this.level != null) {
                this.level.playSound(null, this.worldPosition, ModSounds.SENTRY_EJECT.get(), SoundSource.BLOCKS, 0.9f, 1.05f);
            }
            player.sendOverlayMessage(Component.literal("Stored " + playerSuit.displayName + " in Hall of Armor.")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            // Equip stand suit onto player (swapping any currently worn Stark suit cleanly)
            SuitType prevDisplayed = this.displayedSuit;
            ItemStack[] prevStored = new ItemStack[4];
            for (int i = 0; i < 4; i++) {
                prevStored[i] = this.storedArmor[i].copy();
                this.storedArmor[i] = ItemStack.EMPTY;
            }
            this.displayedSuit = SuitType.NONE;

            if (playerSuit != SuitType.NONE) {
                storeFromPlayer(player, playerSuit);
            } else {
                // Return non-Stark armor pieces to inventory so nothing is ever lost
                if (prevDisplayed == SuitType.MARK46) {
                    returnOrDropSlot(player, EquipmentSlot.HEAD);
                    returnOrDropSlot(player, EquipmentSlot.CHEST);
                    returnOrDropSlot(player, EquipmentSlot.LEGS);
                    returnOrDropSlot(player, EquipmentSlot.FEET);
                } else {
                    returnOrDropSlot(player, EquipmentSlot.CHEST);
                }
            }

            if (prevDisplayed == SuitType.MARK46) {
                player.setItemSlot(EquipmentSlot.HEAD, prevStored[0]);
                player.setItemSlot(EquipmentSlot.CHEST, prevStored[1]);
                player.setItemSlot(EquipmentSlot.LEGS, prevStored[2]);
                player.setItemSlot(EquipmentSlot.FEET, prevStored[3]);
            } else {
                player.setItemSlot(EquipmentSlot.CHEST, prevStored[1]);
                if (player instanceof ServerPlayer sp) {
                    SuitState st = SuitStateManager.getServer(sp);
                    st.suit = prevDisplayed;
                    st.transformed = true;
                    st.transformProgress = 1.0f;
                    SuitStateManager.syncToTracking(sp);
                }
            }

            markUpdated();
            if (this.level != null) {
                this.level.playSound(null, this.worldPosition, ModSounds.FACEPLATE_CLOSE.get(), SoundSource.BLOCKS, 0.95f, 1.0f);
            }
            player.sendOverlayMessage(Component.literal("Equipped " + prevDisplayed.displayName + "!")
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private void storeFromPlayer(Player player, SuitType suit) {
        this.displayedSuit = suit;
        if (suit == SuitType.MARK46) {
            this.storedArmor[0] = player.getItemBySlot(EquipmentSlot.HEAD).copy();
            this.storedArmor[1] = player.getItemBySlot(EquipmentSlot.CHEST).copy();
            this.storedArmor[2] = player.getItemBySlot(EquipmentSlot.LEGS).copy();
            this.storedArmor[3] = player.getItemBySlot(EquipmentSlot.FEET).copy();
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        } else {
            this.storedArmor[1] = player.getItemBySlot(EquipmentSlot.CHEST).copy();
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }
    }

    private static void returnOrDropSlot(Player player, EquipmentSlot slot) {
        ItemStack existing = player.getItemBySlot(slot);
        if (!existing.isEmpty()) {
            if (!player.getInventory().add(existing.copy())) {
                player.drop(existing.copy(), false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    public void dropContents(ServerLevel level, BlockPos pos) {
        for (int i = 0; i < 4; i++) {
            if (!storedArmor[i].isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, storedArmor[i]);
                storedArmor[i] = ItemStack.EMPTY;
            }
        }
        displayedSuit = SuitType.NONE;
    }

    private void markUpdated() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("suit", displayedSuit.id);
        output.putBoolean("glass_case", glassCase);
        for (int i = 0; i < 4; i++) {
            if (!storedArmor[i].isEmpty()) {
                output.store("armor_" + i, ItemStack.CODEC, storedArmor[i]);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.displayedSuit = SuitType.fromId(input.getStringOr("suit", "none"));
        this.glassCase = input.getBooleanOr("glass_case", true);
        for (int i = 0; i < 4; i++) {
            this.storedArmor[i] = input.read("armor_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
