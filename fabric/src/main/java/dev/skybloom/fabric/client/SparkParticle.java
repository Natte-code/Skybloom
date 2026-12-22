package dev.skybloom.fabric.client;

import dev.skybloom.Sparks;
import net.minecraft.client.particle.AnimatedParticle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

import java.util.Random;

/** A spark that behaves like vanilla's firework spark, with the lifetime and gravity of its shape. */
final class SparkParticle extends AnimatedParticle {
    private static final Random PIECES = new Random();

    private final ParticleManager particles;
    private final Sparks.Spark spark;
    /** Times as large as a rocket's spark. */
    private final float size;
    private boolean trail;
    private int delay;
    private boolean spinning;
    private int swim;

    SparkParticle(ParticleManager particles, ClientWorld world, SpriteProvider sprites,
                  double x, double y, double z, Sparks.Spark spark, float size) {
        super(world, x, y, z, sprites, spark.gravity());
        this.particles = particles;
        this.spark = spark;
        this.size = size;
        trail = spark.trail();
        delay = spark.delay();
        spinning = spark.spinning();
        swim = spark.swim();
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
        if (!spark.twinkle() || age < maxAge / 3 || (age + maxAge) / 3 % 2 == 0) {
            super.buildGeometry(vertices, camera, tickDelta);
        }
    }

    /**
     * Looking for blocks in the way is most of the work of a spark, and nearly all of them burn above
     * everything there is. One heightmap for each end of the step tells.
     */
    private boolean nearBlocks() {
        double lowest = y + Math.min(0, velocityY) - 1;
        return lowest < world.getTopY(Heightmap.Type.WORLD_SURFACE, MathHelper.floor(x), MathHelper.floor(z))
            || lowest < world.getTopY(Heightmap.Type.WORLD_SURFACE, MathHelper.floor(x + velocityX), MathHelper.floor(z + velocityZ));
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
        if (swim != 0) {
            double[] v = Sparks.Spark.steer(swim++, velocityX, velocityY, velocityZ);
            velocityX = v[0];
            velocityY = v[1];
            velocityZ = v[2];
        }
        collidesWithWorld = nearBlocks();
        super.tick();
        if (dead) return;
        if (spark.split() > 0 && age == Sparks.SPLIT_AGE) {
            for (int i = 0; i < spark.split(); i++) {
                particles.addParticle(new SparkParticle(particles, world, spriteProvider, x, y, z, Sparks.piece(spark, PIECES), size));
            }
            markDead();
        } else if (trail && age < maxAge / 2 && (age + maxAge) % 2 == 0) {
            SparkParticle left = new SparkParticle(particles, world, spriteProvider, x, y, z, spark, size);
            left.trail = false;
            left.delay = 0;
            left.spinning = false;
            left.swim = 0;
            left.velocityX = left.velocityY = left.velocityZ = 0;
            left.gravityStrength = Sparks.GRAVITY;
            left.maxAge = 48 + random.nextInt(12);
            left.age = left.maxAge / 2;
            left.red = red;
            left.green = green;
            left.blue = blue;
            particles.addParticle(left);
        }
    }
}
