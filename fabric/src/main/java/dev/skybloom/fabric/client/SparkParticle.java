package dev.skybloom.fabric.client;

import dev.skybloom.Flight;
import dev.skybloom.Sparks;
import net.minecraft.client.particle.AnimatedParticle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;

import java.util.Random;

/** A spark that behaves like vanilla's firework spark, with the lifetime and gravity of its shape. */
final class SparkParticle extends AnimatedParticle {
    private final ParticleManager particles;
    private final Sparks.Spark spark;
    /** Times as large as a rocket's spark. */
    private final float size;
    /** Null unless a modifier steers it. */
    private final Flight flight;
    private int delay;
    private boolean spinning;

    SparkParticle(ParticleManager particles, ClientWorld world, SpriteProvider sprites,
                  double x, double y, double z, Sparks.Spark spark, float size) {
        super(world, x, y, z, sprites, spark.gravity());
        this.particles = particles;
        this.spark = spark;
        this.size = size;
        flight = Flight.of(spark);
        delay = spark.delay();
        spinning = spark.spinning();
        velocityX = spark.vx();
        velocityY = spark.vy();
        velocityZ = spark.vz();
        velocityMultiplier = (float) Sparks.DRAG;
        scale *= 0.75f * size;
        maxAge = spark.lifetime();
        setColor(spark.color());
        if (spark.fade() != spark.color()) setTargetColor(spark.fade());
        setAlpha(0.99f);
        setSpriteForAge(sprites);
    }

    @Override public void buildGeometry(VertexConsumer vertices, Camera camera, float tickDelta) {
        if (delay > 0) return;
        if (spark.visible(age)) {
            super.buildGeometry(vertices, camera, tickDelta);
        }
    }

    @Override public void tick() {
        if (delay > 0) {
            delay--;
            return;
        }
        if (spinning) {
            double xSpeed = velocityX;
            velocityX = Sparks.Spark.turnX(xSpeed, velocityZ);
            velocityZ = Sparks.Spark.turnZ(xSpeed, velocityZ);
        }
        if (flight != null) {
            flight.step(velocityX, velocityY, velocityZ);
            velocityX = flight.vx;
            velocityY = flight.vy;
            velocityZ = flight.vz;
        }
        super.tick();
        if (dead) return;
        if (flight != null) move(flight.dx, flight.dy, flight.dz);
        int color = spark.colorAt(age);
        if (color >= 0) setColor(color);
        int pieces = spark.pieces(age);
        if (pieces > 0) {
            Random random = new Random();
            for (int i = 0; i < pieces; i++) {
                particles.addParticle(new SparkParticle(particles, world, spriteProvider, x, y, z, Sparks.piece(spark, random), size));
            }
            markDead();
        } else if (spark.sheds(age)) {
            SparkParticle left = new SparkParticle(particles, world, spriteProvider, x, y, z, spark.shed(48 + random.nextInt(12)), size);
            left.age = left.maxAge / 2;
            left.red = red;
            left.green = green;
            left.blue = blue;
            particles.addParticle(left);
        }
    }
}
