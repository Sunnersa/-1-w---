# Chromatic Aura (Fabric, MC 26.3)

1. สร้างโปรเจกต์ตัวอย่างที่ https://fabricmc.net/develop (เลือก 26.3) แล้วคัดลอก loom_version / loader_version
   ใส่ใน gradle.properties และเทียบ build.gradle กับ template
2. แก้ CLIENT_ID ใน SpotifyClient.java
3. ในแอป Spotify Dashboard ตั้ง Redirect URI = http://127.0.0.1:8888/callback
4. ./gradlew runClient  → ในเกมพิมพ์ /spotify login
คำสั่ง: /spotify login | logout | aura
