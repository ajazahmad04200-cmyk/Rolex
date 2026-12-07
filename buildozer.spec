
[app]

title = Rolex
package.name = rolex
package.domain = org.rolex.azaz

source.dir = .
source.include_exts = py,png,jpg,kv,atlas

version = 0.1

requirements = python3,kivy==2.2.1,requests,urllib3,certifi,charset-normalizer,idna

orientation = portrait
fullscreen = 0

android.permissions = INTERNET

android.api = 33
android.minapi = 21
android.ndk = 25b

android.sdk_path = /home/runner/.buildozer/android/platform/android-sdk

android.accept_sdk_license = True
android.skip_update = True

p4a.branch = master

[buildozer]

log_level = 2
warn_on_root = 1
