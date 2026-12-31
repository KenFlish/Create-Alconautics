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

Build a Create Fluid Tank at least two blocks high and apply the Copper Distillation
Controller. Widths 1×1, 2×2 and 3×3 follow the assembled Create tank. The controller
preserves mash already inside. Heat the base with a Blaze Burner, feed mash into the
bottom layer, and pump vapor from an upper section into a Condenser Coil.
Mount a Create Steam Whistle on the tower to vent pressure. Without a whistle,
continuous boiling ruptures the tower after 60 seconds at normal heat or 30
seconds at superheat. Engineer's Goggles show the pressure.

Build the condenser in a single column or complete 2×2 layers. Feed vapor into the
top from above or through an exposed horizontal face on a multi-layer unit. Collect
moonshine from the bottom layer, or fill a glass bottle there by hand. Each block
contributes 4,000 mB. A single coil accepts vapor from above. Mix wheat or potatoes
with sugar and water in a Create Basin, and use a Spout for automatic bottling.

Place a Dry Chamber in the vapor line before the condenser. A fern or grass
treats up to 1,000 mB of vapor. The condenser turns treated vapor into quality II
moonshine. Manual bottling and the Create Spout preserve that quality.

Leave bottled moonshine in a vanilla barrel for one Minecraft day. Plain
moonshine becomes quality II and moonshine treated in the Dry Chamber becomes
quality III. A batch can age in a barrel once. Create's Spout and Item Drain
preserve the quality of aged drinks.

Dandelion and berry tinctures accept any moonshine quality. The exact grade
determines the potency of their effects. Absinthe requires quality II or III and uses
ferns and grass in a standalone game, or grass and Brewery hops when Brewery is
installed. Tincture age increases effect duration independently of the grade.

Craft two shot glasses from a glass bottle. A full drink fills four glasses.
The glasses preserve the drink grade and the tincture's age at the time of
pouring. Each glass gives half the effect duration and a quarter of the alcohol
dose. Placed shot glasses need a supporting block.

Ponder covers the still, quality, and aging and tinctures. Standalone aging
uses the vanilla barrel. With Brewery 2.0.6, use any part of its large barrel.
Right-click with a bottle to deposit it, use an empty hand to take out the
oldest bottle, or sneak-right-click with an empty hand to check its progress.
Each complete barrel holds four bottles. Moonshine matures after one in-game
day. During that day the barrel accelerates tincture aging up to five years
without increasing its quality. Breaking the barrel drops its bottles once.

Alconautics' alcohol is combined with Brewery's Drunk and Brewin' and Chewin's
Tipsy. Native effects keep their own timers. The Brewery breathalyzer reads
the combined intoxication. Kaleidoscope Tavern drinks add a dose to the
Alconautics counter; milk clears that counter.

Build with JDK 17 and `gradlew.bat build`. Run the distillation integration
test with `gradlew.bat runGameTestServer`. The test uses Create blocks to
verify vapor transfer and bottling.

The condenser coil cools passively, as on NeoForge. The mechanical arm can
deposit herbs in the Dry Chamber. Sea pickles lower intoxication by a level
and keep their usual placement behavior. JEI supplies distillation and barrel
aging categories when installed. Optional Forge compatibility was tested with
Vinery 1.4.41, Diesel Generators 1.3.12 and Create Big Cannons 5.11.2.
