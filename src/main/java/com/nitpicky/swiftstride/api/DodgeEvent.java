package com.nitpicky.swiftstride.api;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Posted on the NeoForge event bus on the server when a player starts a dodge. */
public class DodgeEvent extends Event {
    private final ServerPlayer player;

    public DodgeEvent(ServerPlayer player) {
        this.player = player;
    }

    public ServerPlayer getPlayer() {
        return player;
    }
}
