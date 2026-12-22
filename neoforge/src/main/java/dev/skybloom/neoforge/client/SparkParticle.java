package dev.skybloom.neoforge.client;

import dev.skybloom.Sparks;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;

import java.util.Random;

/**
 * A spark that behaves like vanilla's firework spark, with the lifetime and gravity of its shape. It and
 * everything it leaves behind are drawn {@code size} times as large as a rocket's.
 */
final class SparkParticle extends SimpleAnimatedParticle {
    private final ParticleEngine particles;
    private final Sparks.Spark spark;
    private final float size;
    private boolean trail;
    private int delay;
    private boolean spinning;
    private int swim;

    SparkParticle(ParticleEngine particles, ClientLevel level, SpriteSet sprites,
                  double x, double y, double z, Sparks.Spark spark, float size) {
        super(level, x, y, z, sprites, spark.gravity());
        this.particles = particles;
        this.spark = spark;
        this.size = size;
        trail = spark.trail();
        delay = spark.delay();
        spinning = spark.spinning();
        swim = spark.swim();
        xd = spark.vx();
        yd = spark.vy();
        zd = spark.vz();
        friction = (float) Sparks.DRAG;
        quadSize *= 0.75f * size;
        lifetime = spark.lifetime();
        setColor(spark.color());
        if (spark.fade() != spark.color()) setFadeColor(spark.fade());
        setAlpha(0.99f);
        setSpriteFromAge(sprites);
    }

    @Override
    public void render(VertexConsumer vertices, Camera camera, float tickDelta) {
        if (delay > 0) return;
        if (!spark.twinkle() || age < lifetime / 3 || (age + lifetime) / 3 % 2 == 0) {
            super.render(vertices, camera, tickDelta);
        }
    }

    @Override
    public void tick() {
        if (delay > 0) {
            delay--;
            return;
        }
        if (spinning) {
            double xSpeed = xd;
            xd = Sparks.Spark.turnX(xSpeed, zd);
            zd = Sparks.Spark.turnZ(xSpeed, zd);
        }
        if (swim != 0) {
            double[] v = Sparks.Spark.steer(swim++, xd, yd, zd);
            xd = v[0];
            yd = v[1];
            zd = v[2];
        }
        super.tick();
        if (removed) return;
        if (spark.split() > 0 && age == Sparks.SPLIT_AGE) {
            Random random = new Random();
            for (int i = 0; i < spark.split(); i++) {
                particles.add(new SparkParticle(particles, level, sprites, x, y, z, Sparks.piece(spark, random), size));
            }
            remove();
        } else if (trail && age < lifetime / 2 && (age + lifetime) % 2 == 0) {
            SparkParticle left = new SparkParticle(particles, level, sprites, x, y, z, spark, size);
            left.trail = false;
            left.delay = 0;
            left.spinning = false;
            left.swim = 0;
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
