module.exports = {
  dependencies: {"react-native-webview": {platforms: {
    ios: null,
    ...(process.env.EXPO_TV === "1" ? {} : {android: null}),
  }}},
};
