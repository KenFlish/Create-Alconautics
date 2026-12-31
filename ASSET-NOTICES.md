# Models and textures

The original Blockbench files in `art/source` were supplied by the user for this project. The single and paired bottle models are the updated user-supplied `samogon.bbmodel` and `2samodona.bbmodel`; their original files are preserved unchanged.

The six tincture models (`Oduvan_nastoika`, `2Oduvan_nastoika`, `3Oduvan_nastoika`, `Yagod_nastoika`, `2Yagod_nastoika`, and `Oduvan_i_Yagodna_nastoika`) and their packed textures were supplied by the user and retained unchanged in `art/source`. Multi-bottle geometry is split into independent parts for Foundation placement animations.

Version 0.1.10 uses the updated supplied bottle models, splitting parts by Blockbench group membership. The supplied `yagodna item.png` and `oduvanka_item.png` are retained unchanged as `berry_tincture_item.png` and `dandelion_tincture_item.png` and used as flat hand/inventory sprites; placed drinks retain their separate 3D models.

Version 0.1.11 replaces both tincture item sprites and model atlases with the user's revised PNGs. Their exact bytes are retained in `art/source` as `dandelion_tincture_item.png`, `berry_tincture_item.png`, `dandelion_tincture_atlas.png` and `berry_tincture_atlas.png`. The atlases are also embedded into all six supplied Blockbench model variants without changing geometry or UVs.

The dry chamber uses a native Minecraft JSON model with its original UV layout. The head, condenser and bottles are deterministically converted to OBJ to preserve rotations and glass faces that ordinary JSON cuboids cannot represent; UV orientation is explicitly corrected for the NeoForge OBJ loader. The paired bottle geometry is split into two independently animated parts. Bottle wobble and overlays use the separately installed Foundation library, as Brewery does. No source models or textures from Brewery are redistributed.

Unmodified stock Create textures are referenced by resource identifier (`create:block/...`) and resolved from the separately installed mod. Their bytes are compared before reusing a stock reference: modified textures supplied in the user's models are preserved instead of silently replaced. The updated condenser uses the packed texture embedded in the supplied Blockbench file, without an Aeronautics dependency. All moonshine variants use the supplied `moonshine.png` for their hand and inventory sprite. Placed bottles use the supplied 3D geometry and texture.

The Create boiler gauge models are rendered directly from installed Create, without copying its models. The code integrates with Create under its MIT terms; copyright notice: Copyright (c) The Create Team / The Creators of Create. See https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/LICENSE.md for the original license and asset restrictions.

Dependency JARs in `libs/` are only development inputs and are not embedded in the distributable JAR.

Create Big Cannons and Ritchie's Projectile Library are optional development inputs and are not redistributed. The integration calls Big Cannons' public fluid-effect registration API; no third-party code or artwork is copied. Tincture aging uses an original per-bottle server-clock implementation informed by Vinery's publicly documented behavior, without a Vinery dependency.

The optional Sable integration uses its collision callback API. Sable and its companion/Veil/physics libraries are compile-time inputs and are not redistributed in this mod. JEI and Create: Diesel Generators are also compile-time inputs, not redistributed libraries. The JEI machinery display references installed Create models and its animation/lighting helpers.

The two Ponder structures were supplied by the user (`ponder1_1.nbt` and `ponder2.nbt`). Original files are retained in `art/source`; the packaged scene copies remove saved block-entity world coordinates and owner identifiers. Tutorial scripts add the preparation steps while preserving the supplied layouts.

The distillation card uses the installed Create Mixing/Heating visuals and the installed boiler gauge and animated Blaze Burner. The older reference schematic is retained in the source artwork.

The effect icons were supplied by the user. The growth icon is retained as `art/source/growth_icon.png`. Version 0.1.8 uses the updated shrinking icon from `-.png` and the High Spirits icon from `кураж.png`, retained unchanged as `art/source/shrinking_icon.png` and `courage_icon.png`.

No film music, instrumental extraction, or music disc is included in this version. The previously bundled recording was removed pending permission from the rights holders.

Alconautics recolors the installed Aeronautics levitite animation at runtime when its textures are available. The JAR contains the original translucent white moonshine fallback sprite. The inline Dry Chamber comes from the supplied `dry_inline.bbmodel`.
