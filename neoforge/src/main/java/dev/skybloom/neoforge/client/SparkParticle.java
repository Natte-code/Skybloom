package dev.skybloom.neoforge.client;

import dev.skybloom.Sparks;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;

import java.util.Random;

/** A spark that behaves like vanilla's firework spark, with the lifetime and gravity of its shape. */
final class SparkParticle extends SimpleAnimatedParticle {
    private final ParticleEngine particles;
    private final Sparks.Spark spark;
    private boolean trail;

    SparkParticle(ParticleEngine particles, ClientLevel level, SpriteSet sprites,
                  double x, double y, double z, Sparks.Spark spark) {
        super(level, x, y, z, sprites, spark.gravity());
        this.particles = particles;
        this.spark = spark;
        trail = spark.trail();
        xd = spark.vx();
        yd = spark.vy();
        zd = spark.vz();
        friction = (float) Sparks.DRAG;
        quadSize *= 0.75f;
        lifetime = spark.lifetime();
        setColor(spark.color());
        if (spark.fade() != spark.color()) setFadeColor(spark.fade());
        setAlpha(0.99f);
        setSpriteFromAge(sprites);
    }

    @Override
    public void render(VertexConsumer vertices, Camera camera, float tickDelta) {
        if (!spark.twinkle() || age < lifetime / 3 || (age + lifetime) / 3 % 2 == 0) {
            super.render(vertices, camera, tickDelta);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        if (spark.split() > 0 && age == Sparks.SPLIT_AGE) {
            Random random = new Random();
            for (int i = 0; i < spark.split(); i++) {
                particles.add(new SparkParticle(particles, level, sprites, x, y, z, Sparks.piece(spark, random)));
            }
            remove();
        } else if (trail && age < lifetime / 2 && (age + lifetime) % 2 == 0) {
            SparkParticle left = new SparkParticle(particles, level, sprites, x, y, z, spark);
            left.trail = false;
            left.xd = left.yd = left.zd = 0;
            left.gravity = Sparks.GRAVITY;
            left.lifetime = 48 + random.nextInt(12);
            left.age = left.lifetime / 2;
            left.rCol = rCol;
            left.gCol = gCol;
            left.bCol = bCol;
            particles.add(left);
        }
    }
}
