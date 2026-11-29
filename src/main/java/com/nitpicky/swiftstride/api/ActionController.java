package com.nitpicky.swiftstride.api;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side hook for another mod's moves (attacks, aerial moves...) that need to steer the
 * local player. Register with {@link SwiftStrideApi#registerController}.
 */
public interface ActionController {
    /** True when the attack key should play this controller's move instead of a vanilla swing. */
    boolean handlesAttack(Player player);

    /**
     * The velocity to give the player this tick, or null to leave movement to Swift Stride.
     * While non-null, jumping is blocked and the player's facing isn't turned toward the input.
     *
     * @param current the player's velocity before Swift Stride's own movement
     */
    Vec3 velocity(LocalPlayer player, Vec3 current);

    /** Called when the local player dodges: let go of the move. */
    void cancel();
}
