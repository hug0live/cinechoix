require 'xcodeproj'
path = Dir['ios/*.xcodeproj'].first
project = Xcodeproj::Project.open(path)
app = project.targets.find { |target| target.product_type == 'com.apple.product-type.application' }
tv = ENV.fetch('EXPO_TV') == '1'
platform = tv ? :tvos : :ios
deployment = tv ? '17.0' : '16.4'
target = project.new_target(:ui_test_bundle, 'PrototypeUITests', platform, deployment)
target.add_dependency(app)
group = project.main_group.new_group('PrototypeUITests', '../apple-tests')
target.source_build_phase.add_file_reference(group.new_file('PrototypeUITests.swift'))
target.build_configurations.each do |config|
  config.build_settings.merge!({
    'GENERATE_INFOPLIST_FILE' => 'YES',
    'PRODUCT_BUNDLE_IDENTIFIER' => "fr.cinechoix.prototype.#{tv ? 'tv' : 'ios'}.uitests",
    'SWIFT_VERSION' => '5.0',
    'PRODUCT_NAME' => 'PrototypeUITests',
    'TEST_TARGET_NAME' => app.name,
    'TARGETED_DEVICE_FAMILY' => tv ? '3' : '1,2'
  })
end
project.save
scheme = Xcodeproj::XCScheme.new
scheme.add_build_target(app)
scheme.set_launch_target(app)
scheme.add_test_target(target)
scheme.save_as(path, 'PrototypeSmoke', true)
