# Counter-Strike 2 knife geometry

Karambit, Butterfly Knife, M9 Bayonet and Talon use original Counter-Strike 2 weapon geometry, UVs, vertex normals and vanilla color textures exported in the public CSGOSKINS.GG 3D viewer.

Models and textures are the property of Valve Corporation. They are not covered by this repository's software license. CSGOSKINS.GG is the distribution source, not the author of the Valve models.

Source item pages:

- https://csgoskins.gg/items/karambit-vanilla
- https://csgoskins.gg/items/butterfly-knife-vanilla
- https://csgoskins.gg/items/m9-bayonet-vanilla
- https://csgoskins.gg/items/talon-knife-vanilla

Each `.mesh.json` file records its source GLB URL, SHA-256, original vertex and triangle counts, and the rigid attachment conversion. `scripts/import_cs2_knives.py` rebuilds the runtime meshes from those GLBs using Python and NumPy. The conversion preserves every source triangle and UV without simplifying the geometry. Butterfly's front handle, blade and rear handle retain separate animation attachments; the lock follows the rear handle.

The existing Minecraft arm rig and adapted draw, attack and inspect clips remain in use. This is not the Source 2 rendering engine or a port of its complete material and animation systems. Cobra Vanguard remains a separate custom cosmetic.
