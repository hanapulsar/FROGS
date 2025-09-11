package net.hanapulsar.frogs;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.*;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

public final class Frogs extends JavaPlugin {

    private final Set<Block> targetedBlocks = new HashSet<>();

    @Override
    public void onEnable() {
        getLogger().info("Frogs plugin enabled!");

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            World mainWorld = Bukkit.getServer().getWorlds().get(0);

            for (Frog frog : mainWorld.getEntitiesByClass(Frog.class)) {
                debug("Checking frog at " + locString(frog.getLocation()));

                if (frog.getTongueTarget() != null) {
                    debug("Frog already has a Bukkit tongue target — skipping.");
                    continue;
                }

                Block targetBlock = frog.getTargetBlockExact(5);
                if (targetBlock == null) continue;

                if (targetBlock.getType() == Material.DIRT && !targetedBlocks.contains(targetBlock)) {
                    targetedBlocks.add(targetBlock);

                    Location spawnLoc = targetBlock.getLocation().add(0.5, 0.5, 0.5);

// Spawn a tiny slime as bait (slime is LivingEntity -> AI will consider it)
                    Slime slime = mainWorld.spawn(spawnLoc, Slime.class, s -> {
                        s.setSize(1); // smallest
                        try {
                            s.setInvisible(true); // optional: keep invisible while testing; if not available leave out
                        } catch (NoSuchMethodError ignored) { }
                        s.setInvulnerable(false);
                        s.setAI(true); // allow frog to see it as a living entity
                        s.setSilent(true);
                    });
                    debug("Spawned slime bait at " + locString(spawnLoc));

// Tell Bukkit API frog to target it (server-side)
                    frog.setTongueTarget(slime);
                    debug("Bukkit setTongueTarget(slime) called for frog -> slime at " + locString(spawnLoc));

// Try NMS route using the slime (pass the actual Bukkit entity)
                    boolean nmsSuccess = tryTriggerNmsTongue(frog, slime);

                    if (!nmsSuccess) {
                        debug("NMS attempt failed; falling back to particle tongue simulation.");
                        spawnTongueParticles(frog, spawnLoc);
                    }

// give the frog more time (40 ticks) to eat the slime
                    Bukkit.getScheduler().runTaskLater(this, () -> {
                        boolean eaten = !slime.isValid() || frog.getTongueTarget() == null;
                        if (eaten) {
                            targetBlock.setType(Material.AIR);
                            debug("Block removed (eaten): " + targetBlock.getLocation());
                        } else {
                            slime.remove();
                            debug("Slime removed, frog didn't eat it.");
                        }
                        targetedBlocks.remove(targetBlock);
                    }, 40L); // 40 ticks = 2 seconds // adjust the delay if you want longer/shorter window
                }
            }
        }, 0L, 20L);
    }

    @Override
    public void onDisable() {
        getLogger().info("Frogs plugin disabled!");
    }

    private void debug(String msg) {
        getLogger().info("[DEBUG] " + msg);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage("§a[DEBUG] " + msg);
        }
    }

    private String locString(Location loc) {
        if (loc == null) return "null";
        return String.format("%.2f,%.2f,%.2f", loc.getX(), loc.getY(), loc.getZ());
    }

    private void spawnTongueParticles(Frog frog, Location target) {
        Location start = frog.getEyeLocation();
        Location end = target.clone();

        int points = 10;
        for (int i = 0; i <= points; i++) {
            double x = start.getX() + (end.getX() - start.getX()) * i / (double) points;
            double y = start.getY() + (end.getY() - start.getY()) * i / (double) points;
            double z = start.getZ() + (end.getZ() - start.getZ()) * i / (double) points;
            frog.getWorld().spawnParticle(Particle.ITEM_SLIME, x, y, z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * Safer NMS attempt that only tries a small set of known-safe parameter types:
     * - BlockPos
     * - Vec3 / Vec3d (net.minecraft.world.phys.Vec3)
     * - an Entity-like param (we'll pass the NMS marker handle)
     *
     * Accepts the Bukkit Marker so we can pass the NMS marker entity when appropriate.
     */
    /**
     * Safer NMS attempt to trigger frog tongue animation.
     * Pass the Bukkit Frog and the Bukkit target entity (e.g. Slime).
     */
    private boolean tryTriggerNmsTongue(org.bukkit.entity.Frog frog, org.bukkit.entity.Entity targetEntity) {
        try {
            // 1) Get NMS frog handle
            Method frogGetHandle = frog.getClass().getMethod("getHandle");
            Object nmsFrog = frogGetHandle.invoke(frog);
            debug("Obtained NMS frog handle: " + nmsFrog.getClass().getName());

            // 2) Try to obtain NMS target handle (if target has getHandle)
            Object nmsTarget = null;
            try {
                Method targetGetHandle = targetEntity.getClass().getMethod("getHandle");
                nmsTarget = targetGetHandle.invoke(targetEntity);
                debug("Obtained NMS target handle: " + nmsTarget.getClass().getName());
            } catch (NoSuchMethodException ignore) {
                debug("Target entity does not expose getHandle(); will try BlockPos/Vec3 fallbacks.");
            }

            // 3) Build a BlockPos for fallback (center of target block)
            Class<?> blockPosClass = Class.forName("net.minecraft.core.BlockPos");
            Constructor<?> bpCtor = null;
            for (Constructor<?> c : blockPosClass.getConstructors()) {
                Class<?>[] pts = c.getParameterTypes();
                if (pts.length == 3 &&
                        ((pts[0] == int.class && pts[1] == int.class && pts[2] == int.class) ||
                                (pts[0] == double.class && pts[1] == double.class && pts[2] == double.class))) {
                    bpCtor = c;
                    break;
                }
            }
            if (bpCtor == null) {
                debug("No suitable BlockPos constructor found; aborting NMS tongue attempt.");
                return false;
            }
            Location center = targetEntity.getLocation().add(0.0, 0.0, 0.0);
            Object blockPos;
            Class<?>[] bpParams = bpCtor.getParameterTypes();
            if (bpParams[0] == int.class) {
                blockPos = bpCtor.newInstance(center.getBlockX(), center.getBlockY(), center.getBlockZ());
            } else {
                blockPos = bpCtor.newInstance(center.getX(), center.getY(), center.getZ());
            }
            debug("Constructed BlockPos: " + blockPos);

            // 4) Find safe candidate setter method on NMS frog
            Method candidate = null;
            Class<?> candidateParam = null;
            for (Method m : nmsFrog.getClass().getMethods()) {
                String name = m.getName().toLowerCase();
                if (!(name.contains("tongue") || name.contains("target"))) continue;
                if (m.getParameterCount() != 1) continue;
                Class<?> p = m.getParameterTypes()[0];
                String pName = p.getSimpleName().toLowerCase();

                // Accept only safe parameter types: BlockPos, Vec3-like, or an entity-like type (if we have nmsTarget)
                boolean accept = false;
                if (p.isAssignableFrom(blockPosClass) || blockPosClass.isAssignableFrom(p)) {
                    accept = true;
                } else if (pName.contains("vec3") || pName.contains("vec3d")) {
                    accept = true;
                } else if (nmsTarget != null && (p.isAssignableFrom(nmsTarget.getClass()) || p.getName().toLowerCase().contains("entity"))) {
                    accept = true;
                }

                if (accept) {
                    candidate = m;
                    candidateParam = p;
                    break;
                }
            }

            if (candidate == null) {
                debug("No safe candidate method found on NMS frog (searched for *tongue*/*target* methods).");
                return false;
            }
            debug("Selected NMS method: " + candidate.getName() + " param=" + candidateParam.getName());

            // 5) Build argument for candidate method
            Object arg = null;
            if (candidateParam.isAssignableFrom(blockPosClass) || blockPosClass.isAssignableFrom(candidateParam)) {
                arg = blockPos;
            } else {
                String pn = candidateParam.getSimpleName().toLowerCase();
                if (pn.contains("vec3")) {
                    try {
                        Class<?> vec3Class = Class.forName("net.minecraft.world.phys.Vec3");
                        Constructor<?> vecCtor = vec3Class.getConstructor(double.class, double.class, double.class);
                        arg = vecCtor.newInstance(center.getX(), center.getY(), center.getZ());
                    } catch (Throwable ve) {
                        debug("Failed to construct Vec3: " + ve.getClass().getSimpleName() + " " + ve.getMessage());
                        return false;
                    }
                } else if (nmsTarget != null && candidateParam.isAssignableFrom(nmsTarget.getClass())) {
                    arg = nmsTarget;
                } else if (nmsTarget != null && candidateParam.getName().toLowerCase().contains("entity")) {
                    arg = nmsTarget;
                } else {
                    debug("Candidate parameter not safe to build: " + candidateParam.getName());
                    return false;
                }
            }

            // 6) Invoke candidate method on nmsFrog
            try {
                candidate.invoke(nmsFrog, arg);
                debug("Invoked NMS method " + candidate.getName() + " with arg type " + (arg == null ? "null" : arg.getClass().getName()));
            } catch (Throwable invEx) {
                debug("Invocation of candidate method failed: " + invEx.getClass().getSimpleName() + " " + invEx.getMessage());
                return false;
            }

            // 7) Obtain entityId and synchedEntityData and extract tracked-values list
            Method getId = nmsFrog.getClass().getMethod("getId");
            int entityId = (Integer) getId.invoke(nmsFrog); // <-- entityId declared here so it's available for debug below

            debug("NMS frog entityId = " + entityId);

            Method getEntityData = nmsFrog.getClass().getMethod("getEntityData");
            Object synchedEntityData = getEntityData.invoke(nmsFrog);

            // find a method that returns List<?> (common names: packDirty, getNonDefaultValues)
            Method listGetter = null;
            for (String candidateName : new String[] {"packDirty", "getNonDefaultValues", "getNonDefault", "getAll", "pack"}) {
                try {
                    Method m = synchedEntityData.getClass().getMethod(candidateName);
                    if (java.util.List.class.isAssignableFrom(m.getReturnType())) {
                        listGetter = m;
                        break;
                    }
                } catch (NoSuchMethodException ignored) { }
            }

            if (listGetter == null) {
                debug("Could not find a SynchedEntityData -> List<?> extractor. Aborting packet send.");
                return false;
            }

            @SuppressWarnings("unchecked")
            java.util.List<?> trackedValues = (java.util.List<?>) listGetter.invoke(synchedEntityData);
            if (trackedValues == null) {
                debug("Tracked values list is null; aborting packet send.");
                return false;
            }

            // 8) Construct ClientboundSetEntityDataPacket using (int, List) ctor
            Class<?> packetClass = Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket");
            Constructor<?> packetCtor = null;
            for (Constructor<?> c : packetClass.getConstructors()) {
                Class<?>[] pts = c.getParameterTypes();
                if (pts.length >= 2 && pts[0] == int.class && java.util.List.class.isAssignableFrom(pts[1])) {
                    packetCtor = c;
                    break;
                }
            }
            if (packetCtor == null) {
                debug("No suitable ClientboundSetEntityDataPacket constructor found.");
                return false;
            }

            Object packet;
            try {
                packet = packetCtor.newInstance(entityId, trackedValues);
            } catch (IllegalArgumentException iae) {
                // try fallback with boolean param if present
                try {
                    packet = packetCtor.newInstance(entityId, trackedValues, true);
                } catch (Throwable ex2) {
                    debug("Failed to construct metadata packet: " + ex2.getClass().getSimpleName() + " " + ex2.getMessage());
                    return false;
                }
            }

            // 9) Send packet to nearby players and log success
            double maxDistSq = 64 * 64;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.getWorld().equals(frog.getWorld())) continue;
                if (p.getLocation().distanceSquared(frog.getLocation()) > maxDistSq) continue;

                try {
                    Method playerGetHandle = p.getClass().getMethod("getHandle");
                    Object nmsPlayer = playerGetHandle.invoke(p);

                    // find connection field
                    Field connectionField = null;
                    for (Field f : nmsPlayer.getClass().getFields()) {
                        String fname = f.getName().toLowerCase();
                        if (fname.contains("connection") || fname.contains("playerconnection") || fname.contains("b")) {
                            connectionField = f;
                            break;
                        }
                    }
                    if (connectionField == null) {
                        for (Field f : nmsPlayer.getClass().getDeclaredFields()) {
                            String fname = f.getName().toLowerCase();
                            if (fname.contains("connection") || fname.contains("playerconnection") || fname.contains("b")) {
                                f.setAccessible(true);
                                connectionField = f;
                                break;
                            }
                        }
                    }
                    if (connectionField == null) {
                        debug("Could not find connection field on NMS player for " + p.getName());
                        continue;
                    }
                    Object connection = connectionField.get(nmsPlayer);

                    // find send method on connection
                    Method sendMethod = null;
                    for (Method m : connection.getClass().getMethods()) {
                        if (m.getParameterCount() == 1) {
                            Class<?> pt = m.getParameterTypes()[0];
                            if (pt.getSimpleName().toLowerCase().contains("packet") || pt.isAssignableFrom(packetClass)) {
                                sendMethod = m;
                                break;
                            }
                        }
                    }
                    if (sendMethod == null) {
                        debug("Could not locate send/packet method on player connection for " + p.getName());
                        continue;
                    }

                    sendMethod.invoke(connection, packet);
                    debug("Sent metadata packet to player " + p.getName() + " for frog entityId " + entityId);
                    // after spawning slime and NMS setTongueTarget + packet send
                    Bukkit.getScheduler().runTaskLater(this, () -> {
                        boolean started = tryStartShootTongueGoal(frog);
                        debug("tryStartShootTongueGoal returned: " + started);
                    }, 2L); // run 2 ticks later to align with AI
                } catch (Throwable ex) {
                    debug("Error sending packet to player " + p.getName() + ": " + ex.getClass().getSimpleName() + " " + ex.getMessage());
                }
            }

            // success
            return true;
        } catch (Throwable t) {
            getLogger().log(java.util.logging.Level.WARNING, "[Frogs] NMS reflection failed: " + t.getClass().getName() + " - " + t.getMessage());
            t.printStackTrace();
            return false;
        }
    }

    /**
     * Try to find the frog's ShootTongue goal and call its start() method reflectively.
     * Returns true if we located a candidate goal and invoked start().
     *
     * This is conservative: it only considers goal instances whose class name contains
     * "tongue", "shoot", or "frog" and calls only their start() method (no other mutation).
     */
    private boolean tryStartShootTongueGoal(org.bukkit.entity.Frog frog) {
        try {
            // 1) get NMS frog handle
            Method getHandle = frog.getClass().getMethod("getHandle");
            Object nmsFrog = getHandle.invoke(frog);
            debug("tryStartShootTongueGoal: got NMS frog: " + nmsFrog.getClass().getName());

            // 2) Search for a field or method that looks like a GoalSelector/goal list
            Class<?> cur = nmsFrog.getClass();
            Object goalSelectorObj = null;
            while (cur != null && goalSelectorObj == null) {
                // look for fields containing "goal" in the name or whose type's simple name contains "goal"
                for (Field f : cur.getDeclaredFields()) {
                    String fname = f.getName().toLowerCase();
                    String ftype = f.getType().getSimpleName().toLowerCase();
                    if (fname.contains("goal") || ftype.contains("goal") || fname.contains("selector")) {
                        try {
                            f.setAccessible(true);
                            Object val = f.get(nmsFrog);
                            if (val != null) {
                                goalSelectorObj = val;
                                debug("Found goal selector candidate via field: " + f.getName() + " type=" + f.getType().getName());
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                // check methods too
                if (goalSelectorObj == null) {
                    for (Method m : cur.getDeclaredMethods()) {
                        String mname = m.getName().toLowerCase();
                        if (mname.contains("goals") || mname.contains("selector") || mname.contains("goal")) {
                            try {
                                m.setAccessible(true);
                                Object val = null;
                                if (m.getParameterCount() == 0) {
                                    val = m.invoke(nmsFrog);
                                    if (val != null) {
                                        goalSelectorObj = val;
                                        debug("Found goal selector candidate via method: " + m.getName() + " return=" + val.getClass().getName());
                                        break;
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }
                cur = cur.getSuperclass();
            }

            if (goalSelectorObj == null) {
                debug("tryStartShootTongueGoal: no GoalSelector-like field/method found on frog.");
                return false;
            }

            // 3) Inspect the goal selector object for a collection of goals
            // We'll look for fields that are Collection/List/Set/Map and iterate them.
            Object goalsCollection = null;
            Class<?> gsClass = goalSelectorObj.getClass();
            for (Field f : gsClass.getDeclaredFields()) {
                Class<?> ft = f.getType();
                if (java.util.Collection.class.isAssignableFrom(ft) || java.util.Map.class.isAssignableFrom(ft) || ft.isArray()) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(goalSelectorObj);
                        if (val != null) {
                            goalsCollection = val;
                            debug("Found goals container field on selector: " + f.getName() + " type=" + ft.getName());
                            break;
                        }
                    } catch (Throwable ignored) {}
                }
            }

            // 4) Fallback: try methods on goalSelector to get internal goals
            if (goalsCollection == null) {
                for (Method m : gsClass.getDeclaredMethods()) {
                    if (m.getParameterCount() == 0) {
                        String mn = m.getName().toLowerCase();
                        if (mn.contains("get") || mn.contains("all") || mn.contains("available") || mn.contains("goals")) {
                            try {
                                m.setAccessible(true);
                                Object val = m.invoke(goalSelectorObj);
                                if (val != null && (val instanceof java.util.Collection || val.getClass().isArray() || val instanceof java.util.Map)) {
                                    goalsCollection = val;
                                    debug("Found goals container via method: " + m.getName() + " return=" + val.getClass().getName());
                                    break;
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                }
            }

            if (goalsCollection == null) {
                debug("tryStartShootTongueGoal: failed to find an iterable goals container on GoalSelector (selector class: " + gsClass.getName() + ")");
                return false;
            }

            // 5) Iterate candidate goal wrappers and extract the actual Goal object
            java.util.List<Object> goalWrappers = new java.util.ArrayList<>();
            if (goalsCollection.getClass().isArray()) {
                Object[] arr = (Object[]) goalsCollection;
                for (Object o : arr) goalWrappers.add(o);
            } else if (goalsCollection instanceof java.util.Collection) {
                goalWrappers.addAll((java.util.Collection<?>) goalsCollection);
            } else if (goalsCollection instanceof java.util.Map) {
                goalWrappers.addAll(((java.util.Map<?,?>) goalsCollection).values());
            } else {
                debug("Goals container not iterable of known types: " + goalsCollection.getClass().getName());
                return false;
            }

            // 6) For each wrapper, try to find the goal instance and if its class name looks like ShootTongue, call start()
            for (Object wrapper : goalWrappers) {
                if (wrapper == null) continue;
                // attempt to extract underlying goal
                Object goalObj = null;
                Class<?> wClass = wrapper.getClass();
                // common field names within wrappers: "goal", "a", "b", "task", "goalTask"
                for (Field f : wClass.getDeclaredFields()) {
                    String fn = f.getName().toLowerCase();
                    if (fn.contains("goal") || fn.equals("a") || fn.equals("task") || fn.contains("selector") || fn.contains("goaltask")) {
                        try {
                            f.setAccessible(true);
                            Object val = f.get(wrapper);
                            if (val != null) {
                                goalObj = val;
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                // fallback: if wrapper itself looks like a Goal (implements some Goal interface), treat wrapper as goal
                if (goalObj == null) {
                    goalObj = wrapper;
                }

                if (goalObj == null) continue;
                String gClassName = goalObj.getClass().getName().toLowerCase();
                // look for keywords "tongue", "shoot", "shoottongue", "tonguetarget"
                if (gClassName.contains("tongue") || gClassName.contains("shoot")) {
                    debug("Found candidate goal: " + goalObj.getClass().getName() + " — attempting to call start() on it.");

                    // find start() method and invoke it
                    try {
                        Method startMethod = null;
                        for (Method m : goalObj.getClass().getMethods()) {
                            if (m.getName().equalsIgnoreCase("start") && m.getParameterCount() == 0) {
                                startMethod = m;
                                break;
                            }
                        }
                        if (startMethod == null) {
                            // maybe method name is 'a' (obfuscated) — try any no-arg method, but only if name suspicious
                            for (Method m : goalObj.getClass().getMethods()) {
                                if (m.getParameterCount() == 0 && (m.getName().equals("a") || m.getName().equals("b") || m.getName().equals("c"))) {
                                    startMethod = m;
                                    break;
                                }
                            }
                        }
                        if (startMethod != null) {
                            startMethod.setAccessible(true);
                            startMethod.invoke(goalObj);
                            debug("Invoked start() on goal " + goalObj.getClass().getName());
                            return true;
                        } else {
                            debug("No start() found on goal class " + goalObj.getClass().getName());
                        }
                    } catch (Throwable invEx) {
                        debug("Failed to invoke start() on goal: " + invEx.getClass().getSimpleName() + " " + invEx.getMessage());
                    }
                } // end if candidate name matched
            } // end for each wrapper

            debug("No matching ShootTongue goal started (no goal with 'tongue'/'shoot' name invoked).");
            return false;
        } catch (Throwable t) {
            getLogger().warning("[Frogs] tryStartShootTongueGoal failed: " + t.getClass().getSimpleName() + " " + t.getMessage());
            t.printStackTrace();
            return false;
        }
    }

    /**
     * Try to construct a suitable argument instance for a candidate parameter type.
     * Returns null if none of the heuristics worked.
     */
    private Object tryBuildArgForParam(Class<?> param, Class<?> blockPosClass, Object blockPosInstance, Block targetBlock) {
        try {
            // 1) If param accepts BlockPos directly
            if (param.isAssignableFrom(blockPosClass)) {
                return blockPosInstance;
            }

            // 2) Try constructors on param: prefer (BlockPos), (int,int,int), (double,double,double)
            for (Constructor<?> c : param.getConstructors()) {
                Class<?>[] pts = c.getParameterTypes();
                Object[] args = new Object[pts.length];
                boolean ok = true;
                for (int i = 0; i < pts.length; i++) {
                    Class<?> ptype = pts[i];
                    if (ptype.isAssignableFrom(blockPosClass)) {
                        args[i] = blockPosInstance;
                    } else if (ptype == int.class) {
                        // require exactly 3 ints sequence; if length matches 3 and all int, fill them
                        if (pts.length == 3) {
                            args[0] = targetBlock.getX();
                            args[1] = targetBlock.getY();
                            args[2] = targetBlock.getZ();
                            break;
                        } else {
                            ok = false;
                            break;
                        }
                    } else if (ptype == double.class) {
                        if (pts.length == 3) {
                            args[0] = (double) targetBlock.getX();
                            args[1] = (double) targetBlock.getY();
                            args[2] = (double) targetBlock.getZ();
                            break;
                        } else {
                            ok = false;
                            break;
                        }
                    } else {
                        // Unknown parameter type for constructor - skip this constructor
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
                try {
                    c.setAccessible(true);
                    return c.newInstance(args);
                } catch (Throwable ignore) {
                    // try next constructor
                }
            }

            // 3) Try static factory methods on param that accept BlockPos or ints
            for (Method m : param.getDeclaredMethods()) {
                if (!Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] pts = m.getParameterTypes();
                Object[] args = new Object[pts.length];
                boolean ok = true;
                for (int i = 0; i < pts.length; i++) {
                    Class<?> ptype = pts[i];
                    if (ptype.isAssignableFrom(blockPosClass)) {
                        args[i] = blockPosInstance;
                    } else if (ptype == int.class && pts.length == 3) {
                        args[0] = targetBlock.getX();
                        args[1] = targetBlock.getY();
                        args[2] = targetBlock.getZ();
                        break;
                    } else if (ptype == double.class && pts.length == 3) {
                        args[0] = (double) targetBlock.getX();
                        args[1] = (double) targetBlock.getY();
                        args[2] = (double) targetBlock.getZ();
                        break;
                    } else {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
                try {
                    m.setAccessible(true);
                    Object maybe = m.invoke(null, args);
                    if (maybe != null && param.isAssignableFrom(maybe.getClass())) return maybe;
                } catch (Throwable ignored) { }
            }

            // nothing worked
            return null;
        } catch (Throwable t) {
            return null;
        }
    }
}