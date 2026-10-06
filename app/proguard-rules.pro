# Orchard Keyboard keeps no special classes: everything it needs is referenced directly from code or the manifest.
# The enums below are walked with `entries`, which R8 handles, but keeping them makes crash traces readable.
-keep enum app.orchard.keyboard.** { *; }
