const { AndroidConfig, withStringsXml } = require("expo/config-plugins");

module.exports = (config, displayName) => withStringsXml(config, config => {
  const name = AndroidConfig.Resources.buildResourceItem({ name: "app_name", value: displayName });
  config.modResults = AndroidConfig.Strings.setStringItem([name], config.modResults);
  return config;
});
