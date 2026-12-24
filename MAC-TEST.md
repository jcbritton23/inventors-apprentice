# Free test copy on a Mac

This is the setup people use to make mods. It's for trying this mod out, and needs no Minecraft purchase. To really play, use the steps on the [main page](README.md).

You need about 3 GB free. It uses about 1.5 GB once it's done.

1. On the [main page](../../), press the green **Code** button, then **Download ZIP**.
2. Open Downloads. If the file still ends in `.zip`, double-click it to make a folder.
3. Open the `inventors-apprentice-main` folder and find the file named **`setup-mac.sh`**.
4. Open **Terminal** (press Command + Space, type `Terminal`, press Return).
5. Type `bash` and a space. Don't press Return yet.
6. Drag **just the `setup-mac.sh` file**, not the whole folder, into the Terminal window. Then press Return.
7. If it asks to use your Downloads folder, click **Allow**.

You'll see "1 of 3 Copying the mod." The first time downloads about 1 GB, which usually takes 5 to 15 minutes. Terminal may look stuck, but it's working, and Minecraft opens by itself. Leave the Terminal window open while you play.

**Next time:** open the `InventorsApprentice` folder in your home folder (in Finder, press Command + Shift + H) and double-click **Play**.

**To update:** delete the old zip and `inventors-apprentice-main` folder from Downloads, then do the same steps again. Your test worlds are kept.

**To see the meteorite right away:** in a Creative world, press **T**, type `/meteor`, and press Return.

**To remove it:** delete the `InventorsApprentice` folder from your home folder. Your test worlds are in there too.

**If Terminal says:**

- **"is a directory":** you dragged in the folder. Open it and drag in `setup-mac.sh` instead.
- **"No such file or directory":** the file moved or was renamed. Do steps 5 and 6 again.
- **"STOPPED":** the words after it say what to fix.
