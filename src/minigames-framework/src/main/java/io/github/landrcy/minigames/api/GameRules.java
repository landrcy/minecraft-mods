package io.github.landrcy.minigames.api;

/**
 * Declarative gameplay rules automatically enforced by the framework's event bridge.
 * <p>
 * Minigames provide a default {@link GameRules} in their {@link GameDefinition} and can swap
 * active rules dynamically at runtime (for example, enabling PvP after a grace period).
 */
public record GameRules(
        boolean allowPvp,
        boolean allowDamage,
        boolean allowFallDamage,
        boolean allowHunger,
        boolean allowBlockBreak,
        boolean allowBlockPlace,
        boolean allowItemDrop,
        boolean allowItemPickup,
        boolean allowNaturalRegen,
        boolean keepInventoryOnDeath,
        boolean lockPlayersInBounds,
        boolean rollbackBlocksOnReset
) {
    /** Safe lobby defaults: no damage, no block edits, no hunger, no item drops. */
    public static final GameRules LOBBY_SAFE = builder().build();

    /** Standard PvP arena preset with damage and PvP enabled, arena blocks protected. */
    public static final GameRules PVP_ARENA = builder()
            .allowPvp(true)
            .allowDamage(true)
            .allowFallDamage(true)
            .allowNaturalRegen(true)
            .lockPlayersInBounds(true)
            .build();

    /** Builder preset allowing arena block modification with automatic rollback on reset. */
    public static final GameRules DESTRUCTIBLE_ARENA = builder()
            .allowDamage(true)
            .allowBlockBreak(true)
            .allowBlockPlace(true)
            .lockPlayersInBounds(true)
            .rollbackBlocksOnReset(true)
            .build();

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return new Builder()
                .allowPvp(allowPvp)
                .allowDamage(allowDamage)
                .allowFallDamage(allowFallDamage)
                .allowHunger(allowHunger)
                .allowBlockBreak(allowBlockBreak)
                .allowBlockPlace(allowBlockPlace)
                .allowItemDrop(allowItemDrop)
                .allowItemPickup(allowItemPickup)
                .allowNaturalRegen(allowNaturalRegen)
                .keepInventoryOnDeath(keepInventoryOnDeath)
                .lockPlayersInBounds(lockPlayersInBounds)
                .rollbackBlocksOnReset(rollbackBlocksOnReset);
    }

    public static final class Builder {
        private boolean allowPvp = false;
        private boolean allowDamage = false;
        private boolean allowFallDamage = false;
        private boolean allowHunger = false;
        private boolean allowBlockBreak = false;
        private boolean allowBlockPlace = false;
        private boolean allowItemDrop = false;
        private boolean allowItemPickup = false;
        private boolean allowNaturalRegen = true;
        private boolean keepInventoryOnDeath = true;
        private boolean lockPlayersInBounds = false;
        private boolean rollbackBlocksOnReset = true;

        public Builder allowPvp(boolean value) {
            this.allowPvp = value;
            return this;
        }

        public Builder allowDamage(boolean value) {
            this.allowDamage = value;
            return this;
        }

        public Builder allowFallDamage(boolean value) {
            this.allowFallDamage = value;
            return this;
        }

        public Builder allowHunger(boolean value) {
            this.allowHunger = value;
            return this;
        }

        public Builder allowBlockBreak(boolean value) {
            this.allowBlockBreak = value;
            return this;
        }

        public Builder allowBlockPlace(boolean value) {
            this.allowBlockPlace = value;
            return this;
        }

        public Builder allowItemDrop(boolean value) {
            this.allowItemDrop = value;
            return this;
        }

        public Builder allowItemPickup(boolean value) {
            this.allowItemPickup = value;
            return this;
        }

        public Builder allowNaturalRegen(boolean value) {
            this.allowNaturalRegen = value;
            return this;
        }

        public Builder keepInventoryOnDeath(boolean value) {
            this.keepInventoryOnDeath = value;
            return this;
        }

        public Builder lockPlayersInBounds(boolean value) {
            this.lockPlayersInBounds = value;
            return this;
        }

        public Builder rollbackBlocksOnReset(boolean value) {
            this.rollbackBlocksOnReset = value;
            return this;
        }

        public GameRules build() {
            return new GameRules(
                    allowPvp,
                    allowDamage,
                    allowFallDamage,
                    allowHunger,
                    allowBlockBreak,
                    allowBlockPlace,
                    allowItemDrop,
                    allowItemPickup,
                    allowNaturalRegen,
                    keepInventoryOnDeath,
                    lockPlayersInBounds,
                    rollbackBlocksOnReset
            );
        }
    }
}
