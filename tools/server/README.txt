ALL CLEAR @VERSION@ - SERVER

You need Java 21 (64-bit) and about 10 GB of free memory.

1. Unzip this into its own folder.
2. Run start.bat (Windows) or "sh start.sh" (Linux, macOS). It installs NeoForge and downloads the mods.
3. It stops once or twice on the first run:
   - Create Aeronautics and Subtle Effects can't be downloaded automatically: their authors only allow that from
     the CurseForge site. The window shows the links. Put the jars in the mods folder and start again.
   - To accept Mojang's EULA, set eula=true in eula.txt and start again.
4. When it says "Done", players can join. Everyone needs All Clear @VERSION@, the same version as the server.

Memory is set in user_jvm_args.txt, everything else in server.properties.
Keep allow-flight=true (aircraft) and spawn-protection=0 (players wake up in the lander, at spawn).

To update: stop the server, back up the world folder, delete the pack folder, unzip the new version over
this one and start. Your world and settings are kept.
