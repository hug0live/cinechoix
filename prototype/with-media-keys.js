const {withMainActivity} = require("expo/config-plugins");

module.exports = config => {
  if (process.env.EXPO_TV !== "1") return config;
  return withMainActivity(config, config => {
    const source = config.modResults.contents;
    const marker = "  override fun getMainComponentName()";
    if (!source.includes(marker)) throw new Error("MainActivity Expo inattendue");
    config.modResults.contents = source.replace(marker, `  override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
    if (event.keyCode in listOf(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        android.view.KeyEvent.KEYCODE_MEDIA_PLAY, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE)) {
      if (event.action == android.view.KeyEvent.ACTION_UP) {
        (application as com.facebook.react.ReactApplication).reactHost?.currentReactContext
          ?.getJSModule(com.facebook.react.modules.core.DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
          ?.emit("cinechoixMediaKey", null)
      }
      return true
    }
    return super.dispatchKeyEvent(event)
  }

${marker}`);
    return config;
  });
};
