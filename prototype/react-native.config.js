module.exports = process.env.EXPO_TV === "1" ? {
  dependencies: {"react-native-webview": {platforms: {ios: null}}}
} : {};
