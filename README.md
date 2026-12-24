# Inventor's Apprentice

A Minecraft mod. Mix ordinary items into materials nobody has seen before, name them, build with them, and invent your way to the moon.

This is an early test version. Use a new world, not one you care about.

## Install (about 10 minutes, once)

You need **Minecraft: Java Edition**, version **26.4.1**. Phones, tablets, consoles, and Bedrock Edition won't work.

1. **Get Minecraft.** Install the launcher from [minecraft.net](https://www.minecraft.net/download), sign in, and play Java Edition once. Then close the game and the launcher.
2. **Get Fabric.** Download the installer from [fabricmc.net](https://fabricmc.net/use/installer/) and open it. Choose Minecraft version **26.4.1**, leave the rest alone, and press **Install**.
3. **Get the mod.** On the [Releases page](../../releases/latest), download both files ending in `.jar`:
   - `inventors-apprentice-0.5.0.jar`
   - `fabric-api-0.170.1+26.4.1.jar`

   Don't open them. They aren't programs.
4. **Put both files in the mods folder.** If there's no folder named `mods`, make one.
   - **Windows:** press Windows key + R, type `%appdata%\.minecraft`, press Enter
   - **Mac:** in Finder, press Command + Shift + G, type `~/Library/Application Support/minecraft`, press Return
5. **Play.** Open the launcher, pick the **fabric-loader-26.4.1** profile next to the Play button, and press Play.

## Free test copy on a Mac

This is the setup people use to make mods. It's for trying this mod out, and needs no Minecraft purchase. To really play, use the install steps above.

You need about 3 GB free. It uses about 1.5 GB once it's done.

1. On this page, press the green **Code** button, then **Download ZIP**.
2. Open Downloads. If the file still ends in `.zip`, double-click it to make a folder.
3. Open the `inventors-apprentice-main` folder and find the file named **`setup-mac.sh`**.
4. Open **Terminal** (press Command + Space, type `Terminal`, press Return).
5. Type `bash` and a space. Don't press Return yet.
6. Drag **just the `setup-mac.sh` file**, not the whole folder, into the Terminal window. Then press Return.
7. If it asks to use your Downloads folder, click **Allow**.

You'll see "1 of 3 Copying the mod." The first time downloads about 1 GB, then Minecraft opens by itself. Leave the Terminal window open while you play.

**Next time:** open the `InventorsApprentice` folder in your home folder (in Finder, press Command + Shift + H) and double-click **Play**.

**To update:** delete the old zip and `inventors-apprentice-main` folder from Downloads, then do the same steps again. Your test worlds are kept.

**To remove it:** delete the `InventorsApprentice` folder from your home folder. Your test worlds are in there too.

**If Terminal says:**

- **"is a directory":** you dragged in the folder. Open it and drag in `setup-mac.sh` instead.
- **"No such file or directory":** the file moved or was renamed. Do steps 5 and 6 again.
- **"STOPPED":** the words after it say what to fix.

## Start

Make a new world. You start with a Lab: put it down, right-click it, and follow the hints. Press **J** for help.

In Creative, the Inventor's Apprentice tab has everything else.

## Updating a regular install

Close Minecraft, delete the old `inventors-apprentice` file from `mods`, and put the new one in. Keep the `fabric-api` file. Your inventions are kept, but new things only appear in land and moon you haven't visited yet, so a new world is best.

## If a regular install doesn't work

- **No Inventor's Apprentice tab, and J does nothing:** you're probably in the normal profile. Pick the Fabric one.
- **It says something is missing or incompatible:** check that both files are in `mods` and the version is 26.4.1.
- **To remove it:** delete the two files from `mods`.

Fabric API is made by the [FabricMC project](https://github.com/FabricMC/fabric) and shared under the Apache 2.0 license.
