const tv = process.env.EXPO_TV === "1";
module.exports = {
  name: "CinéChoix Prototype",
  slug: "cinechoix-tv-prototype",
  version: "0.1.0",
  orientation: tv ? "landscape" : "portrait",
  userInterfaceStyle: "dark",
  ios: { bundleIdentifier: tv ? "fr.cinechoix.prototype.tv" : "fr.cinechoix.prototype", supportsTablet: true },
  android: { package: tv ? "fr.cinechoix.prototype.tv" : "fr.cinechoix.prototype" },
  plugins: [["@react-native-tvos/config-tv", { isTV: tv }], "./with-streaming-queries", "./with-media-keys"]
};
