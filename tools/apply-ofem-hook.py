#!/usr/bin/env python3
"""Fuegt den OFEM-Hook in Entity.java ein (nach ./gradlew applyAllPatches). Idempotent."""
import sys, pathlib

p = pathlib.Path("paper-server/src/minecraft/java/net/minecraft/world/entity/Entity.java")
if not p.exists():
    sys.exit("Entity.java nicht gefunden - erst './gradlew applyAllPatches' ausfuehren, im Repo-Root starten.")
s = p.read_text(encoding="utf8")
if "OptimizedFastEntityMovement" in s:
    print("Hook schon vorhanden."); sys.exit(0)

old = """        ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.getCollisionsForBlocksOrWorldBorder(
            this.level, (Entity)(Object)this, initialCollisionBox, potentialCollisionsVoxel, potentialCollisionsBB,
            ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.COLLISION_FLAG_CHECK_BORDER, null
        );
        potentialCollisionsBB.addAll(entityAABBs);
        final Vec3 collided = ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.performCollisions(movement, currentBox, potentialCollisionsVoxel, potentialCollisionsBB);
"""
new = """        // OFEM start - optimized fast entity movement (port of Carpet TIS Addition)
        final Vec3 collided;
        if (this.level.paperConfig().collisions.optimizedFastEntityMovement
            && io.papermc.paper.util.OptimizedFastEntityMovement.checkMovement(movement)) {
            collided = io.papermc.paper.util.OptimizedFastEntityMovement.collide(this.level, (Entity)(Object)this, movement, currentBox, initialCollisionBox, entityAABBs);
        } else {
        ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.getCollisionsForBlocksOrWorldBorder(
            this.level, (Entity)(Object)this, initialCollisionBox, potentialCollisionsVoxel, potentialCollisionsBB,
            ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.COLLISION_FLAG_CHECK_BORDER, null
        );
        potentialCollisionsBB.addAll(entityAABBs);
        collided = ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.performCollisions(movement, currentBox, potentialCollisionsVoxel, potentialCollisionsBB);
        }
        // OFEM end
"""
if s.count(old) != 1:
    sys.exit("Anker nicht gefunden (Paper-Code hat sich geaendert?). Schick mir die Methode collide() aus Entity.java.")
p.write_text(s.replace(old, new), encoding="utf8")
print("OFEM-Hook eingefuegt.")
