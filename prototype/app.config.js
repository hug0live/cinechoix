const tv = process.env.EXPO_TV === "1";
const asset = name => `./assets/brand/${name}.png`;
const layers = width => ({ front: asset(`tv-front-${width}`), back: asset(`tv-back-${width}`) });
const displayName = "Cineligia";
const backgroundColor = "#182637";

module.exports = {
  // Expo derives the Xcode project and scheme names from this field.
  name: "CinéChoix Prototype",
  slug: "cinechoix-tv-prototype",
  version: "0.1.0",
  icon: asset("icon"),
  orientation: tv ? "landscape" : "portrait",
  userInterfaceStyle: "dark",
  ios: {
    bundleIdentifier: tv ? "fr.cinechoix.prototype.tv" : "fr.cinechoix.prototype",
    supportsTablet: true,
    infoPlist: { CFBundleDisplayName: displayName, CFBundleName: displayName }
  },
  android: {
    package: tv ? "fr.cinechoix.prototype.tv" : "fr.cinechoix.prototype",
    allowBackup: false,
    adaptiveIcon: {
      foregroundImage: asset("adaptive"),
      monochromeImage: asset("adaptive"),
      backgroundColor
    }
  },
  plugins: [
    ["./with-display-name", displayName],
    ["expo-splash-screen", { image: asset("mark"), imageWidth: tv ? 160 : 100, backgroundColor }],
    ["@react-native-tvos/config-tv", {
      isTV: tv,
      androidTVBanner: asset("tv-banner"),
      appleTVImages: {
        iconLayers: layers(1280),
        iconSmallLayers: layers(400),
        iconSmall2xLayers: layers(800),
        topShelf: asset("shelf-1920"),
        topShelf2x: asset("shelf-3840"),
        topShelfWide: asset("shelf-2320"),
        topShelfWide2x: asset("shelf-4640")
      }
    }],
    "./with-streaming-queries",
    "./with-media-keys"
  ]
};
