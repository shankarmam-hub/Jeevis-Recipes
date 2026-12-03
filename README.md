# Jeevis Recipes (offline Android app)

Recipe scaler for Crisp7 & Jeevis. Enter each recipe for its base quantity (e.g. 1000 g),
then type any batch size (e.g. 5000 g) to get every ingredient's quantity. Procedure and notes are kept with each recipe.
Everything is stored offline on the phone. Use **Backup** to share a backup to WhatsApp/Drive.

## Build the APK
1. Create a new GitHub repo (e.g. `JeevisRecipes`) and upload all these files, keeping the folders (including `.github`).
2. Open the **Actions** tab → "Build Jeevis Recipes APK" runs automatically (or press *Run workflow*).
3. When it finishes, open the run → download **JeevisRecipes-APK** → unzip → install `app-debug.apk` on the phone.

The app screen itself is `app/src/main/assets/index.html` (you can also open it in a phone browser to try it).
