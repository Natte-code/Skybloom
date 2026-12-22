package dev.skybloom.neoforge.client;

import dev.skybloom.Flight;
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
    /** Null unless a modifier steers it. */
    private final Flight flight;
    private int delay;
    private boolean spinning;

    SparkParticle(ParticleEngine particles, ClientLevel level, SpriteSet sprites,
                  double x, double y, double z, Sparks.Spark spark, float size) {
        super(level, x, y, z, sprites, spark.gravity());
        this.particles = particles;
        this.spark = spark;
        this.size = size;
        flight = Flight.of(spark);
        delay = spark.delay();
        spinning = spark.spinning();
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
        if (spark.visible(age)) {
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
        if (flight != null) {
            flight.step(xd, yd, zd);
            xd = flight.vx;
            yd = flight.vy;
            zd = flight.vz;
        }
        super.tick();
        if (removed) return;
        if (flight != null) move(flight.dx, flight.dy, flight.dz);
        int color = spark.colorAt(age);
        if (color >= 0) setColor(color);
        int pieces = spark.pieces(age);
        if (pieces > 0) {
            Random random = new Random();
            for (int i = 0; i < pieces; i++) {
                particles.add(new SparkParticle(particles, level, sprites, x, y, z, Sparks.piece(spark, random), size));
            }
            remove();
        } else if (spark.sheds(age)) {
            SparkParticle left = new SparkParticle(particles, level, sprites, x, y, z, spark.shed(48 + random.nextInt(12)), size);
            left.age = left.lifetime / 2;
            left.rCol = rCol;
            left.gCol = gCol;
            left.bCol = bCol;
            particles.add(left);
        }
    }
}
