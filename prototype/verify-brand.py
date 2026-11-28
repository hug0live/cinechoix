"""Check launcher identities and artwork after a two-platform Expo prebuild."""
import json
from pathlib import Path
import plistlib
import struct
import sys
import xml.etree.ElementTree as ET

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path.cwd()
app = root / "android/app/src/main"
manifest = ET.parse(app / "AndroidManifest.xml").find("application")
android = "{http://schemas.android.com/apk/res/android}"
tv = manifest.get(android + "banner") is not None
bundle = "fr.cinechoix.prototype.tv" if tv else "fr.cinechoix.prototype"

assert ET.parse(app / "res/values/strings.xml").find("./string[@name='app_name']").text == "Cineligia"
assert f"applicationId '{bundle}'" in (root / "android/app/build.gradle").read_text()
adaptive = ET.parse(app / "res/mipmap-anydpi-v26/ic_launcher.xml")
assert adaptive.find("monochrome") is not None
assert ET.parse(app / "res/values/colors.xml").find("./color[@name='splashscreen_background']").text.upper() == "#182637"


def png_size(path):
    with path.open("rb") as image:
        header = image.read(24)
    assert header[:8] == b"\x89PNG\r\n\x1a\n", path
    return struct.unpack(">II", header[16:24])


ios = root / "ios/CinChoixPrototype"
info = plistlib.loads((ios / "Info.plist").read_bytes())
assert info["CFBundleDisplayName"] == info["CFBundleName"] == "Cineligia"
project = root / "ios/CinChoixPrototype.xcodeproj"
assert (project / "xcshareddata/xcschemes/CinChoixPrototype.xcscheme").is_file()
assert f'PRODUCT_BUNDLE_IDENTIFIER = "{bundle}";' in (project / "project.pbxproj").read_text()
story = ET.parse(ios / "SplashScreen.storyboard")
assert story.getroot().get("targetRuntime") == ("AppleTV" if tv else "iOS.CocoaTouch")
assert story.find('.//imageView[@image="SplashScreenLogo"]') is not None
assert story.find('.//color[@name="SplashScreenBackground"]') is not None

catalog = ios / "Images.xcassets"
if tv:
    assert manifest.get(android + "banner") == "@drawable/tv_banner"
    assert png_size(app / "res/drawable-xhdpi/tv_banner.png") == (320, 180)
    catalog = catalog / "TVAppIcon.brandassets"
    assert (catalog / "Contents.json").is_file()
    sizes = sorted(png_size(path) for path in catalog.rglob("*.png"))
    assert sizes == sorted([(400, 240), (800, 480), (1280, 768)] * 2 +
                           [(1920, 720), (3840, 1440), (2320, 720), (4640, 1440)])
else:
    icons = catalog / "AppIcon.appiconset"
    image = json.loads((icons / "Contents.json").read_text())["images"][0]
    assert png_size(icons / image["filename"]) == (1024, 1024)

print(f"{bundle} · Cineligia · icônes, splash et scheme vérifiés")
