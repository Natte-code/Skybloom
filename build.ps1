$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$root = "build/$([guid]::NewGuid())"
$pack = "build/generated/pack"
# Recipes and item names for Skybloom items; only the mod jars carry them, never the data pack.
$mod = "build/generated/mod"
New-Item -ItemType Directory -Force "$root/tools", "build/libs" | Out-Null
# Each run compiles and tests in its own folder so stale classes never leak into a build; it is
# removed afterwards, whether the build passed or failed. The generated data pack stays in
# build/generated/pack for the loader projects, and the release jars in build/libs.
try {
    javac --release 21 -d "$root/tools" common/Willow.java common/Ring.java common/ParticleEngine.java common/Palm.java common/Peony.java common/Colors.java common/ClientRenderer.java common/BurstQueue.java common/ParticleBudget.java common/LaunchEvent.java common/LaunchLimiter.java common/BurstSound.java common/Distribution.java common/Modifier.java common/Star.java common/Rocket.java common/Dyes.java common/StarPalette.java common/Shapes.java common/Spiral.java common/Saturn.java common/DoubleRing.java common/Helix.java common/Comet.java common/Crossette.java common/StarShape.java common/Flower.java common/Rain.java common/Snowflake.java common/Dandelion.java common/Heart.java common/Brocade.java common/Jellyfish.java common/Waterfall.java common/Chrysanthemum.java common/Echo.java common/Butterfly.java common/Crown.java common/Vortex.java Shapes24Test.java common/Facing.java common/Volley.java common/Sparks.java common/LaunchSchedule.java common/Showcase.java common/Show.java common/Celebrations.java common/PatternJournal.java common/LaunchAwards.java common/ModifierCatalog.java ProgressionTest.java ModifierCatalogTest.java AdvancementResources.java LaunchAwardsTest.java Generate.java Tests.java RingTest.java EngineTest.java Preview.java ClientRendererTest.java BurstQueueTest.java ParticleBudgetTest.java LaunchEventTest.java ColorsTest.java GeometryTest.java PackTest.java WillowRegression.java SideCheck.java SideCheckTest.java BurstSoundTest.java StarTest.java RocketTest.java DyesTest.java StarPaletteTest.java common/Patterns.java common/Crafting.java CraftingTest.java PatternsTest.java ShapesTest.java ShapesSpinTest.java ShapesFigureTest.java FacingTest.java VolleyTest.java CelebrationsTest.java common/Table.java common/TableWork.java common/TableView.java common/TablePreview.java TableTest.java common/Cake.java common/CakePlan.java common/CakeCrafting.java common/CakeLoot.java common/CakeThemes.java common/Caliber.java common/ShellEvent.java common/Sky.java common/Ignition.java common/Letters.java LettersTest.java common/Drawing.java common/DrawingBoard.java common/DrawingEdit.java DrawingTest.java CakeResources.java CakeTest.java
    java -ea -cp "$root/tools" Tests
    java -ea -cp "$root/tools" RingTest
    java -ea -cp "$root/tools" EngineTest
    java -ea -cp "$root/tools" BurstQueueTest
    java -ea -cp "$root/tools" ParticleBudgetTest
    java -ea -cp "$root/tools" ClientRendererTest
    java -ea -cp "$root/tools" LaunchEventTest
    jar --create --file build/preview.jar --main-class Preview -C "$root/tools" .
    java -ea -cp "$root/tools" GeometryTest
    java -ea -cp "$root/tools" ColorsTest
    java -ea -cp "$root/tools" SideCheckTest
    java -ea -cp "$root/tools" BurstSoundTest
    java -ea -cp "$root/tools" StarTest
    java -ea -cp "$root/tools" RocketTest
    java -ea -cp "$root/tools" DyesTest
    java -ea -cp "$root/tools" StarPaletteTest
    java -ea -cp "$root/tools" PatternsTest
    java -ea -cp "$root/tools" CraftingTest
    java -ea -cp "$root/tools" ShapesTest
    java -ea -cp "$root/tools" ShapesSpinTest
    java -ea -cp "$root/tools" ShapesFigureTest
    java -ea -cp "$root/tools" FacingTest
    java -ea -cp "$root/tools" VolleyTest
    java -ea -cp "$root/tools" CelebrationsTest
    java -ea -cp "$root/tools" TableTest
    java -ea -cp "$root/tools" CakeTest
    java -ea -cp "$root/tools" LettersTest
    java -ea -cp "$root/tools" DrawingTest
    java -ea -cp "$root/tools" LaunchAwardsTest
    java -ea -cp "$root/tools" ModifierCatalogTest
    java -ea -cp "$root/tools" ProgressionTest
    java -ea -cp "$root/tools" Shapes24Test
    foreach ($dir in $pack, $mod) {
        if (Test-Path $dir) { Remove-Item -LiteralPath $dir -Recurse -Force }
        New-Item -ItemType Directory -Force $dir | Out-Null
    }
    java -cp "$root/tools" Generate $pack $mod
    java -ea -cp "$root/tools" WillowRegression $pack
    $packDir = (Resolve-Path $pack).Path
    $modDir = (Resolve-Path $mod).Path

    # Each loader is its own Gradle project with a pinned, checksum-verified wrapper:
    # Loom 1.9.2 on Gradle 8.12 for Fabric, NeoGradle 7.1.38 on Gradle 9.2.1 for NeoForge.
    foreach ($loader in 'fabric','neoforge') {
        $version = (Get-Content "$loader/gradle.properties" | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
        $gradlew = if ($IsWindows) { "./$loader/gradlew.bat" } else { "./$loader/gradlew" }
        & $gradlew -p $loader --no-daemon --console=plain "-PpackDir=$packDir" "-PmodDir=$modDir" clean build
        $jar = "build/libs/skybloom-$version-$loader.jar"
        Copy-Item "$loader/build/libs/skybloom-$version-$loader.jar" $jar -Force
        java -ea -cp "$root/tools" PackTest $jar $packDir
        # Nothing a dedicated server can load may refer to client-only classes.
        java -cp "$root/tools" SideCheck $jar $loader
        Write-Output "Built $jar"
    }
}
finally {
    Remove-Item -LiteralPath $root -Recurse -Force -ErrorAction SilentlyContinue
}
