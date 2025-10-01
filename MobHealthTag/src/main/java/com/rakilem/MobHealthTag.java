package com.rakilem;

import cn.nukkit.Player;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.EntityLiving;
import cn.nukkit.entity.mob.EntityMob;
import cn.nukkit.entity.passive.EntityAnimal;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.entity.EntityRegainHealthEvent;
import cn.nukkit.event.entity.EntitySpawnEvent;
import cn.nukkit.event.entity.EntityDeathEvent;
import cn.nukkit.event.level.LevelUnloadEvent;
import cn.nukkit.level.Level;
import cn.nukkit.plugin.PluginBase;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MobHealthTag extends PluginBase implements Listener {

    // guarda el "nombre base" de la entidad para reconstruir el tag sin concatenaciones
    private final Map<Integer, String> baseNames = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        getLogger().info("MobHealthTag enabled");
        getServer().getPluginManager().registerEvents(this, this);

        // limpiar y reaplicar a todas las entidades cargadas al iniciar
        for (Level level : getServer().getLevels().values()) {
            for (Entity entity : level.getEntities()) {
                if (isMobOrAnimal(entity) && entity instanceof EntityLiving) {
                    baseNames.put((int) entity.getId(), entity.getName());
                    removeNameTag((EntityLiving) entity);
                    updateNameTag((EntityLiving) entity);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        getLogger().info("MobHealthTag disabled");
        // limpiar todos los tags visibles al desactivar
        for (Level level : getServer().getLevels().values()) {
            for (Entity entity : level.getEntities()) {
                if (isMobOrAnimal(entity) && entity instanceof EntityLiving) {
                    removeNameTag((EntityLiving) entity);
                }
            }
        }
        baseNames.clear();
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        Entity entity = event.getEntity();
        if (isMobOrAnimal(entity) && entity instanceof EntityLiving) {
            baseNames.put((int) entity.getId(), entity.getName());
            updateNameTag((EntityLiving) entity);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (isMobOrAnimal(entity) && entity instanceof EntityLiving) {
            EntityLiving living = (EntityLiving) entity;
            // quitar tag antes de recrear
            removeNameTag(living);

            // recrear un tick después con la vida actualizada
            getServer().getScheduler().scheduleDelayedTask(this, () -> {
                if (living.isAlive()) updateNameTag(living);
            }, 1);
        }
    }

    @EventHandler
    public void onEntityHeal(EntityRegainHealthEvent event) {
        Entity entity = event.getEntity();
        if (isMobOrAnimal(entity) && entity instanceof EntityLiving) {
            EntityLiving living = (EntityLiving) entity;
            getServer().getScheduler().scheduleDelayedTask(this, () -> {
                if (living.isAlive()) updateNameTag(living);
            }, 1);
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        if (entity != null) {
            baseNames.remove(entity.getId());
            if (entity instanceof EntityLiving) {
                removeNameTag((EntityLiving) entity);
            }
        }
    }

    @EventHandler
    public void onLevelUnload(LevelUnloadEvent event) {
        // limpiar entradas asociadas a ese level al descargarlo
        Level level = event.getLevel();
        if (level == null) return;
        for (Entity entity : level.getEntities()) {
            baseNames.remove(entity.getId());
        }
    }

    private boolean isMobOrAnimal(Entity entity) {
        return (entity instanceof EntityMob || entity instanceof EntityAnimal) && !(entity instanceof Player);
    }

    private void removeNameTag(EntityLiving entity) {
        try {
            entity.setNameTag("");
            entity.setNameTagVisible(false);
            entity.setNameTagAlwaysVisible(false);
        } catch (Exception ignored) {}
    }

    private void updateNameTag(EntityLiving entity) {
        try {
            String base = baseNames.computeIfAbsent((int) entity.getId(), id -> entity.getName());
            int health = (int) entity.getHealth();
            int max = (int) entity.getMaxHealth();

            double percent = max > 0 ? (double) health / max : 0;
            String color;
            if (percent > 0.66) {
                color = "§a";
            } else if (percent > 0.33) {
                color = "§e";
            } else {
                color = "§c";
            }

            // siempre reescribimos el tag completo usando el nombre base
            entity.setNameTag(base + " " + color + health + "/" + max + "❤");
            entity.setNameTagVisible(true);
            entity.setNameTagAlwaysVisible(true);
        } catch (Exception ignored) {}
    }
}
