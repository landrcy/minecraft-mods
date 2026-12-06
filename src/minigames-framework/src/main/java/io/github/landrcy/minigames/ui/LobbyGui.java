package io.github.landrcy.minigames.ui;

import io.github.landrcy.minigames.api.GameDefinition;
import io.github.landrcy.minigames.api.GameState;
import io.github.landrcy.minigames.api.GameTypeRegistry;
import io.github.landrcy.minigames.arena.Arena;
import io.github.landrcy.minigames.arena.ArenaManager;
import io.github.landrcy.minigames.session.GameSession;
import io.github.landrcy.minigames.session.SessionManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure server-side inventory menu ({@code /mg menu}) allowing vanilla clients to browse
 * and join arenas with zero client-side mods.
 */
public final class LobbyGui implements Listener {

    private final ArenaManager arenaManager;
    private final GameTypeRegistry registry;
    private final SessionManager sessionManager;
    private final MessageService messages;

    public LobbyGui(
            ArenaManager arenaManager,
            GameTypeRegistry registry,
            SessionManager sessionManager,
            MessageService messages
    ) {
        this.arenaManager = arenaManager;
        this.registry = registry;
        this.sessionManager = sessionManager;
        this.messages = messages;
    }

    public void open(Player player) {
        List<Arena> arenas = new ArrayList<>(arenaManager.getAllArenas());
        int rows = Math.max(3, Math.min(6, ((arenas.size() + 8) / 9) + 1));
        int size = rows * 9;

        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(
                holder,
                size,
                messages.parse("<gradient:#ffaa00:#ff5555><bold>Minigames</bold></gradient> <dark_gray>- <white>Arenas")
        );
        holder.setInventory(inv);

        int slot = 0;
        for (Arena arena : arenas) {
            if (slot >= size - 9) {
                break;
            }
            Optional<GameDefinition> defOpt = registry.getDefinition(arena.getGameType());
            Optional<GameSession> sessionOpt = sessionManager.getSessionByArena(arena.getId());

            Material icon = defOpt.map(GameDefinition::icon).orElse(Material.MAP);
            GameState state = sessionOpt.map(GameSession::getState).orElse(GameState.WAITING);
            int currentPlayers = sessionOpt.map(GameSession::getParticipantCount).orElse(0);

            String stateColor = switch (state) {
                case WAITING -> "<green>";
                case STARTING -> "<yellow>";
                case ACTIVE -> "<red>";
                case ENDING, RESETTING -> "<gray>";
            };

            List<Component> lore = new ArrayList<>();
            lore.add(cleanLore("<gray>Game: <white>" + defOpt.map(GameDefinition::displayName).orElse(arena.getGameType())));
            lore.add(cleanLore("<gray>State: " + stateColor + state.name()));
            lore.add(cleanLore("<gray>Players: <aqua>" + currentPlayers + "<dark_gray>/<aqua>" + arena.getMaxPlayers()));
            lore.add(Component.empty());
            if (!arena.isReady()) {
                lore.add(cleanLore("<red>Not configured yet"));
            } else if (state.isJoinable()) {
                lore.add(cleanLore("<yellow>Click to join!"));
            } else {
                lore.add(cleanLore("<red>Match currently in progress"));
            }

            ItemStack item = createItem(icon, "<gold><bold>" + arena.getDisplayName() + "</bold>", lore);
            inv.setItem(slot, item);
            holder.slotToArenaId.put(slot, arena.getId());
            slot++;
        }

        if (arenas.isEmpty()) {
            inv.setItem(13, createItem(
                    Material.BARRIER,
                    "<red>No Arenas Configured",
                    List.of(
                            cleanLore("<gray>Admins can create an arena with:"),
                            cleanLore("<yellow>/mg admin create <name> <gameType>")
                    )
            ));
        }

        // Bottom toolbar: Leave button if in a session, Close button
        int bottomStart = size - 9;
        if (sessionManager.isInSession(player.getUniqueId())) {
            inv.setItem(bottomStart + 3, createItem(
                    Material.RED_BED,
                    "<red><bold>Leave Current Game",
                    List.of(cleanLore("<gray>Click to exit and restore your state."))
            ));
            holder.leaveSlot = bottomStart + 3;
        }
        inv.setItem(bottomStart + 8, createItem(
                Material.DARK_OAK_DOOR,
                "<gray>Close Menu",
                List.of()
        ));
        holder.closeSlot = bottomStart + 8;

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return;
        }

        if (slot == holder.closeSlot) {
            player.closeInventory();
            return;
        }
        if (slot == holder.leaveSlot) {
            player.closeInventory();
            sessionManager.leaveSession(player);
            return;
        }
        String arenaId = holder.slotToArenaId.get(slot);
        if (arenaId != null) {
            player.closeInventory();
            sessionManager.joinArena(player, arenaId);
        }
    }

    private ItemStack createItem(Material material, String nameMiniMessage, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(messages.parse(nameMiniMessage).decoration(TextDecoration.ITALIC, false));
            if (!lore.isEmpty()) {
                meta.lore(lore);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Component cleanLore(String miniMessage) {
        return messages.parse(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;
        private final Map<Integer, String> slotToArenaId = new HashMap<>();
        private int leaveSlot = -1;
        private int closeSlot = -1;

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
