# Maintenance for both Minecraft versions

Every Alconautics update targets Minecraft 1.21.1 with NeoForge and Minecraft
1.20.1 with Forge and Create 6.0.8. Implement gameplay changes and fixes on both
lines. Build and test each version independently before publishing its artifact.
Keep version-specific loader code in the corresponding branch and preserve saved
IDs on each line.

The Forge port is in the port/forge-1.20.1 branch. Its active source set is
src/forge120. The 2.1.3 NeoForge sources inherited from the public repository are
retained as reference and excluded from the Forge build.

## First playable slice

Use two to eight empty Create Fluid Tanks in a single column. Apply the Copper
Distillation Controller and heat the base with a Blaze Burner. Feed mash into
the bottom block and pump vapor from an upper block to the top of a Condenser
Coil. Collect the output from the sides or bottom, or use a glass bottle on the
coil. A Create Basin accepts wheat or potatoes with sugar and water. The Spout
can fill bottles with the resulting moonshine.

This preview implements the basic distillation loop. Wider towers, multiblock
coils, pressure, Dry Chamber, aging, tinctures, shots, intoxication, and optional
integrations still need to be ported. During testing use a new 1.20.1 world.

Build with JDK 17 and `gradlew.bat build`. Run the distillation integration
test with `gradlew.bat runGameTestServer`. The test uses Create blocks to
verify vapor transfer and bottling.
