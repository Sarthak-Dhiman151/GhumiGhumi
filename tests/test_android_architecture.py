"""Structural checks only; these do not execute Android, WorkManager or a download."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'android/app/src/main/java/org/ghumighumi/app'


class AndroidArchitectureTest(unittest.TestCase):
    def test_download_requires_immutable_metadata_and_checks_integrity(self) -> None:
        config = (JAVA / 'ModelConfig.kt').read_text()
        worker = (JAVA / 'ModelDownloadWorker.kt').read_text()
        self.assertIn('uri.host == "huggingface.co"', config)
        self.assertIn('[0-9a-f]{40}', config)
        self.assertIn('[0-9a-f]{64}', config)
        self.assertIn('800_000_000L', config)
        catalog = (JAVA / 'ModelCatalog.kt').read_text()
        self.assertIn('1_117_320_512L', catalog)
        self.assertIn('ModelCatalog.find(id)', worker)
        self.assertIn('ModelCatalog.VERIFY_ONLY', worker)
        self.assertIn('MessageDigest.getInstance("SHA-256")', worker)
        self.assertIn('Content-Range', worker)
        self.assertIn('partial.renameTo(final)', worker)
        self.assertIn('setForeground(foregroundInfo())', worker)

    def test_chat_fallback_does_not_call_a_model_or_network(self) -> None:
        for name in ('ChatScreen.kt', 'ChatRouter.kt'):
            text = (JAVA / name).read_text()
            self.assertNotIn('NativeRunner', text)
            self.assertNotIn('HttpURLConnection', text)
        router = (JAVA / 'ChatRouter.kt').read_text()
        self.assertLess(router.index('emergency.any(text::contains)'), router.index('live.any(text::contains)'))

    def test_online_map_is_explicitly_opt_in_and_has_lifecycle_cleanup(self) -> None:
        source = (JAVA / 'MapScreen.kt').read_text()
        self.assertIn('var online by remember { mutableStateOf(false) }', source)
        self.assertIn('https://tiles.openfreemap.org/styles/liberty', source)
        self.assertIn('if (!online)', source)
        self.assertIn('onClick = { online = false;', source)
        self.assertIn('mapView.onDestroy()', source)
        self.assertNotIn('lastLocation', source)
        self.assertNotIn('requestLocationUpdates', source)

    def test_refresh_hint_preserves_resolution_and_follows_activity(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        display = (JAVA / 'DisplayRefreshController.kt').read_text()
        self.assertIn('refreshController.resume()', main)
        self.assertIn('refreshController.pause()', main)
        self.assertIn('it.physicalWidth == active.physicalWidth', display)
        self.assertIn('it.physicalHeight == active.physicalHeight', display)
        self.assertIn('attrs.preferredRefreshRate = rate', display)
        self.assertIn('unregisterDisplayListener(this)', display)
        self.assertNotIn('preferredDisplayModeId', display)

    def test_map_pin_redraw_and_streaming_updates_are_bounded(self) -> None:
        map_screen = (JAVA / 'MapScreen.kt').read_text()
        service = (JAVA / 'AlphaChatService.kt').read_text()
        self.assertIn('LaunchedEffect(readyMap, pins)', map_screen)
        self.assertNotIn('update = { readyMap?.let { renderPins', map_screen)
        self.assertIn('updates.shouldPublish(SystemClock.elapsedRealtime())', service)
        self.assertIn('it.copy(text = latestText)', service)
        self.assertIn('AlphaStage.STOPPING', service)

    def test_ui_keeps_adaptive_navigation_and_truthful_preview_states(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        chat = (JAVA / 'ChatScreen.kt').read_text()
        self.assertIn('ModalNavigationDrawer(', main)
        self.assertIn('NavigationDrawerItem(', main)
        # App navigation belongs in the drawer, not in a bottom navigation panel.
        for bottom_navigation in ('bottomBar =', 'NavigationBar(', 'BottomNavigation('):
            self.assertNotIn(bottom_navigation, main)
        for destination in ('nav_chat', 'nav_nearby', 'nav_map', 'nav_safety', 'nav_settings'):
            self.assertIn(f'Destination(R.string.{destination}', main)
        self.assertIn('onClick = { selected = index; scope.launch { drawer.close() } }', main)
        self.assertIn('R.string.open_navigation', main)
        self.assertIn('R.string.close_navigation', main)
        self.assertNotIn('onSafety', main)
        self.assertIn('BackHandler(enabled = selected != 0', main)
        self.assertIn('FilledIconButton(onClick = { voiceOpen = true }', chat)
        self.assertIn('R.string.home_driver_note', chat)
        self.assertIn('R.string.chat_unavailable', chat)
        self.assertIn('R.string.source_local_checks', chat)
        self.assertIn('VoiceControls(model,', chat)
        self.assertIn('Intent.ACTION_DIAL', chat)

    def test_all_screens_inset_system_bars_and_display_cutouts(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        chat = (JAVA / 'ChatScreen.kt').read_text()
        activity = main[main.index('class MainActivity'):main.index('private data class Destination')]
        self.assertIn('WindowInsets.systemBars.union(WindowInsets.displayCutout)', activity)
        self.assertLess(activity.index('.windowInsetsPadding('), activity.index('GuideApp('))
        # Keyboard insets remain handled by chat rather than the app-wide wrapper.
        self.assertIn('.imePadding()', chat)
        self.assertNotIn('WindowInsets.ime', activity)

    def test_chat_ui_shows_truthful_status_and_model_free_emergency(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        chat = (JAVA / 'ChatScreen.kt').read_text()
        status = (JAVA / 'ChatStatusStrip.kt').read_text()
        emergency = (JAVA / 'EmergencyUi.kt').read_text()
        voice = (JAVA / 'VoiceControls.kt').read_text()
        self.assertIn('enableEdgeToEdge()', main)
        self.assertIn('ChatStatusStrip()', main)
        self.assertIn('NET_CAPABILITY_VALIDATED', status)
        self.assertIn('R.string.status_no_pack', status)
        self.assertIn('rememberSelectedModel()', status)
        self.assertIn('R.string.chat_unavailable', chat)
        self.assertIn('R.string.download_region_pack', chat)
        self.assertIn('onClick = { showConsent = true }', chat)
        self.assertIn('onClick = { question = prompt }', chat)
        self.assertIn('scroll.scrollToItem(turns.lastIndex + 1)', chat)
        self.assertIn('EmergencyButton(onClick = { coordinator.stop(); showEmergency = true })', voice)
        self.assertIn('phase == VoicePhase.LISTENING', voice)
        self.assertIn('Intent.ACTION_DIAL', emergency)
        self.assertIn('tel:112', emergency)
        for forbidden in ('ChatRouter', 'AlphaChat', 'LocalSession', 'requestLocationUpdates'):
            self.assertNotIn(forbidden, emergency)
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            root = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in root}
            for name in ('sos_button', 'download_region_pack', 'status_online', 'status_offline',
                         'status_no_pack', 'status_no_model', 'status_model', 'example_kasol',
                         'example_hospital', 'example_driving', 'chat_placeholder'):
                self.assertIn(name, names)

    def test_amber_and_alpha_chip_color_pairs_meet_text_contrast(self) -> None:
        def luminance(hex_color: str) -> float:
            channels = [int(hex_color[i:i+2], 16) / 255 for i in (0, 2, 4)]
            linear = [c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4 for c in channels]
            return .2126 * linear[0] + .7152 * linear[1] + .0722 * linear[2]
        chat = (JAVA / 'ChatScreen.kt').read_text().upper()
        theme = (JAVA / 'GuideTheme.kt').read_text().upper()
        for background, foreground in (('FFE6A5', '3B2700'), ('553A00', 'FFDEA0'),
                                       ('FFDBCC', '3C180A'), ('78341D', 'FFDBCC')):
            source = chat if background in ('FFE6A5', '553A00') else theme
            self.assertIn(background, source)
            self.assertIn(foreground, source)
            a, b = sorted((luminance(background), luminance(foreground)))
            self.assertGreaterEqual((b + .05) / (a + .05), 4.5)

    def test_dark_mode_respects_settings_and_system_bars(self) -> None:
        theme = (JAVA / 'GuideTheme.kt').read_text()
        main = (JAVA / 'MainActivity.kt').read_text()
        bars = (JAVA / 'SystemBars.kt').read_text()
        settings = (JAVA / 'ExploreScreens.kt').read_text()
        benchmark = (JAVA / 'BenchmarkScreen.kt').read_text()
        self.assertIn('useDarkTheme(mode, isSystemInDarkTheme())', theme)
        self.assertIn('GuideSystemBars(window, dark)', main)
        self.assertIn('isAppearanceLightStatusBars = !dark', bars)
        self.assertIn('isAppearanceLightNavigationBars = !dark', bars)
        self.assertIn('"dark" to R.string.option_dark', settings)
        self.assertNotIn('MaterialTheme {', benchmark)

    def test_chat_setup_ui_keeps_warnings_and_recovery_actions(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        chat = (JAVA / 'ChatScreen.kt').read_text()
        voice = (JAVA / 'VoiceControls.kt').read_text()
        setup = main[main.index('private fun ModelSetupScreen'):]
        self.assertLess(setup.index('R.string.skip_setup'), setup.index('ModelSettingsCard()'))
        self.assertIn('LazyColumn(state = scroll', chat)
        self.assertIn('key = { it.id }', chat)
        self.assertIn('R.string.chat_jump_latest', chat)
        self.assertIn('R.string.chat_warning_short', chat)
        self.assertIn('R.string.alpha_chat_warning', chat)
        self.assertIn('R.string.alpha_chat_source', chat)
        self.assertIn('R.string.voice_mode_local', voice)
        self.assertIn('R.string.voice_mode_model', voice)
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            strings = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in strings}
            for name in ('setup_optional', 'model_show_integrity', 'model_hide_integrity',
                         'chat_warning_short', 'chat_safety_details', 'chat_jump_latest',
                         'voice_mode_local', 'voice_mode_model', 'voice_wait_generation',
                         'open_navigation', 'close_navigation', 'chat_options', 'home_mode_local', 'home_mode_model',
                         'home_title', 'home_subtitle', 'home_tap_voice', 'home_driver_note'):
                self.assertIn(name, names)

    def test_intro_is_skippable_and_keeps_model_setup(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        intro = (JAVA / 'OnboardingScreen.kt').read_text()
        self.assertIn('!introSeen && !voiceSetupSeen', main)
        self.assertIn('putBoolean("intro_seen", true)', main)
        self.assertLess(main.index('OnboardingScreen(onComplete'), main.index('ModelSetupScreen(onContinue'))
        self.assertIn('TextButton(onClick = onComplete)', intro)
        self.assertIn('BackHandler(enabled = page > 0)', intro)
        self.assertIn('R.string.intro_safety_detail', intro)
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            root = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in root}
            for name in ('intro_skip', 'intro_setup', 'intro_offline_detail', 'intro_safety_detail', 'intro_privacy_detail'):
                self.assertIn(name, names)

    def test_settings_model_actions_preserve_download_and_safety_boundaries(self) -> None:
        settings = (JAVA / 'ModelSettingsCard.kt').read_text()
        files = (JAVA / 'ModelFiles.kt').read_text()
        download = (JAVA / 'ModelDownloadWorker.kt').read_text()
        removal = (JAVA / 'ModelRemovalWorker.kt').read_text()
        screen = (JAVA / 'ExploreScreens.kt').read_text()
        main = (JAVA / 'MainActivity.kt').read_text()
        self.assertIn('TabRow(selectedTabIndex = tab, modifier = Modifier.fillMaxWidth())', screen)
        self.assertIn('selectableGroup()', screen)
        self.assertIn('ModelFiles.verify(', settings)
        self.assertIn('ExistingWorkPolicy.KEEP', settings)
        self.assertIn('ModelFiles.mutex.withLock', download)
        self.assertIn('ModelFiles.mutex.withLock', removal)
        self.assertIn('generationEnabled) return false', files)
        self.assertIn('model_present_unverified', settings)
        self.assertIn('R.string.model_repair', settings)
        self.assertIn('ModelSettingsCard()', main)
        self.assertIn('ModelSettingsCard()', screen)
        self.assertIn('verifyOnly = true', settings)
        self.assertIn('ModelProbeService', settings)
        self.assertNotIn('NativeRunner', settings)
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            strings = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in strings}
            for name in ('settings_models_tab', 'settings_app_tab', 'settings_info_tab',
                         'model_gate_detail', 'model_verify', 'model_remove', 'model_repair'):
                self.assertIn(name, names)

    def test_settings_layout_preserves_actions_and_truthful_status(self) -> None:
        main = (JAVA / 'MainActivity.kt').read_text()
        screen = (JAVA / 'ExploreScreens.kt').read_text()
        settings = (JAVA / 'ModelSettingsCard.kt').read_text()
        shared = (JAVA / 'SettingsComponents.kt').read_text()
        status = (JAVA / 'ChatStatusStrip.kt').read_text()
        emergency = (JAVA / 'EmergencyUi.kt').read_text()
        voice = (JAVA / 'VoiceSetupCard.kt').read_text()
        self.assertIn('onNavigate = { selected = it }', main)
        for index, name in enumerate(('chat', 'nearby', 'map', 'safety')):
            self.assertIn(f'Triple({index}, R.string.nav_{name}', screen)
        self.assertIn('onClick = { onNavigate(index) }', screen)
        self.assertIn('FlowRow(', status)
        self.assertNotIn('.horizontalScroll(', status)
        self.assertIn('NET_CAPABILITY_VALIDATED', status)
        self.assertIn('R.string.status_no_pack', status)
        self.assertIn('R.string.status_tier', status)
        self.assertIn('Color(0xFFB00020)', emergency)
        self.assertIn('contentColor = Color.White', emergency)
        self.assertIn('minWidth = 48.dp', emergency)
        self.assertIn('R.string.packs_coming_title', screen)
        self.assertIn('R.string.region_size_unknown', screen)
        self.assertIn('R.string.model_how_recommend', settings)
        self.assertIn('ModelCatalog.recommend(memory)', settings)
        self.assertIn('R.string.model_hindi_untested', settings)
        self.assertIn('R.string.model_languages_unverified', settings)
        self.assertLess(settings.index('R.string.model_advanced'), settings.index('R.string.model_show_integrity'))
        for tier in ('lite', 'standard', 'plus'):
            self.assertIn('R.string.model_tier_' + tier, shared)
        self.assertIn('VoicePack.totalBytes', voice)
        self.assertIn('R.string.voice_size_privacy', voice)
        self.assertIn('R.string.voice_license_notice', voice)
        self.assertLess(voice.index('R.string.voice_size_privacy'), voice.index('R.string.voice_download_button'))
        self.assertIn('NetworkType.CONNECTED', voice)
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            root = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in root}
            for name in ('model_tier_lite', 'model_tier_standard', 'model_tier_plus', 'model_detected_ram',
                         'model_ram_unknown', 'model_how_recommend', 'model_advanced', 'model_languages_unverified',
                         'model_hindi_untested', 'region_size_unknown', 'packs_coming_title', 'voice_size_privacy'):
                self.assertIn(name, names)

    def test_catalog_probe_cannot_receive_or_show_user_questions(self) -> None:
        probe = (JAVA / 'ModelProbeService.kt').read_text()
        self.assertIn('ModelFiles.mutex.withLock', probe)
        self.assertIn('ModelFiles.verify(', probe)
        self.assertIn('LocalSession.open(', probe)
        self.assertIn('Say hello in one sentence', probe)
        self.assertNotIn('getStringExtra("prompt")', probe)
        self.assertNotIn('bytes.toString(', probe)
        self.assertIn('session?.cancel()', probe)
        manifest = ET.parse(ROOT / 'android/app/src/main/AndroidManifest.xml').getroot()
        attr = '{http://schemas.android.com/apk/res/android}'
        service = next(s for s in manifest.find('application').findall('service')
                       if s.attrib.get(attr + 'name') == '.ModelProbeService')
        self.assertEqual(service.attrib[attr + 'exported'], 'false')

    def test_alpha_chat_is_debug_only_opt_in_and_local(self) -> None:
        service = (JAVA / 'AlphaChatService.kt').read_text()
        screen = (JAVA / 'ChatScreen.kt').read_text()
        viewmodel = (JAVA / 'ChatViewModel.kt').read_text()
        connection = (JAVA / 'AlphaChatConnection.kt').read_text()
        voice = (JAVA / 'VoiceCoordinator.kt').read_text()
        self.assertIn('if (!BuildConfig.DEBUG || busy', service)
        self.assertIn('ModelFiles.mutex.withLock', service)
        self.assertIn('ModelFiles.verify(', service)
        self.assertIn('LocalSession.open(', service)
        self.assertNotIn('getStringExtra', service)
        self.assertIn('AlertDialog(', screen)
        self.assertIn('R.string.alpha_chat_source', screen)
        self.assertIn('ChatRouter.decide(text) != ChatRouter.Decision.NO_DATA', viewmodel)
        self.assertIn('connection.disconnect()', screen)
        self.assertIn('startForegroundService', connection)
        self.assertIn('cancelResponse?.invoke()', voice)
        root = ET.parse(ROOT / 'android/app/src/main/AndroidManifest.xml').getroot()
        attr = '{http://schemas.android.com/apk/res/android}'
        target = next(s for s in root.find('application').findall('service')
                      if s.attrib.get(attr + 'name') == '.AlphaChatService')
        self.assertEqual('false', target.attrib[attr + 'exported'])
        for folder in ('values', 'values-hi', 'values-b+hi+Latn'):
            strings = ET.parse(ROOT / 'android/app/src/main/res' / folder / 'strings.xml').getroot()
            names = {entry.attrib.get('name') for entry in strings}
            for key in ('alpha_chat_warning', 'alpha_chat_source', 'alpha_voice_prefix', 'alpha_chat_stop'):
                self.assertIn(key, names)

    def test_saved_pins_remain_local_and_are_user_added(self) -> None:
        store = (JAVA / 'SavedPins.kt').read_text()
        self.assertIn('getSharedPreferences("saved_map_pins"', store)
        self.assertIn('latitude.isFinite()', store)
        self.assertIn('MAX_PINS = 100', store)
        self.assertNotIn('HttpURLConnection', store)

    def test_experimental_inference_is_unexported_and_safety_gate_closed(self) -> None:
        policy = (JAVA / 'InferencePolicy.kt').read_text()
        service = (JAVA / 'InferenceService.kt').read_text()
        self.assertIn('const val TRAVEL_GENERATION_ENABLED = false', policy)
        self.assertIn('NoEvidence', policy)
        self.assertIn('on-device inference', (ROOT / 'android/app/src/main/AndroidManifest.xml').read_text())
        self.assertIn('Raw output is deliberately discarded', service)
        self.assertNotIn('HttpURLConnection', service)
        root = ET.parse(ROOT / 'android/app/src/main/AndroidManifest.xml').getroot()
        attr = '{http://schemas.android.com/apk/res/android}'
        service_element = next(s for s in root.find('application').findall('service')
                               if s.attrib.get(attr + 'name') == '.InferenceService')
        self.assertEqual(service_element.attrib[attr + 'exported'], 'false')

    def test_inference_lease_is_single_flight_and_raw_output_stays_blocked(self) -> None:
        control = (JAVA / 'GenerationController.kt').read_text()
        service = (JAVA / 'InferenceService.kt').read_text()
        self.assertIn('closed || busy', control)
        self.assertIn('State.CANCELLING', control)
        self.assertIn('executor.shutdown()', control)
        self.assertIn('InferencePolicy.route', service)
        self.assertIn('Raw output is deliberately discarded', service)
        self.assertNotIn('controller.submit', (JAVA / 'ChatScreen.kt').read_text())

    def test_voice_preview_is_opt_in_and_uses_sherpa_only(self) -> None:
        voice_input = (JAVA / 'SherpaVoiceInput.kt').read_text()
        voice_output = (JAVA / 'SherpaVoiceOutput.kt').read_text()
        controls = (JAVA / 'VoiceControls.kt').read_text()
        coordinator = (JAVA / 'VoiceCoordinator.kt').read_text()
        setup = (JAVA / 'VoiceSetupCard.kt').read_text()
        pack = (JAVA / 'VoicePack.kt').read_text()
        worker = (JAVA / 'VoicePackWorker.kt').read_text()
        self.assertIn('OfflineNemoEncDecCtcModelConfig', voice_input)
        self.assertIn('OfflineTtsVitsModelConfig', voice_output)
        self.assertNotIn('SpeechRecognizer', controls)
        self.assertIn('Lifecycle.Event.ON_STOP', controls)
        self.assertIn('Manifest.permission.RECORD_AUDIO', controls)
        self.assertIn('const val MAX_TURNS = 8', coordinator)
        self.assertIn('const val SESSION_LIMIT_MS = 180_000L', coordinator)
        self.assertIn('enqueueUniqueWork', setup)
        self.assertIn('a8ffc1367991f55519533c4f83f5bc383a7a35a4', pack)
        self.assertIn('MessageDigest.getInstance("SHA-256")', worker)
        self.assertNotIn('NativeRunner', controls)
        self.assertNotIn('InferenceService', controls)

    def test_manifest_declares_download_foreground_service(self) -> None:
        root = ET.parse(ROOT / 'android/app/src/main/AndroidManifest.xml').getroot()
        attr = '{http://schemas.android.com/apk/res/android}'
        permissions = {p.attrib[attr + 'name'] for p in root.findall('uses-permission')}
        self.assertIn('android.permission.FOREGROUND_SERVICE_DATA_SYNC', permissions)
        services = root.find('application').findall('service')
        self.assertTrue(any(s.attrib.get(attr + 'name') == 'androidx.work.impl.foreground.SystemForegroundService'
                            and s.attrib.get(attr + 'foregroundServiceType') == 'dataSync' for s in services))


if __name__ == '__main__':
    unittest.main()
