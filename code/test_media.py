"""Run optional integration tests against the bundled public examples."""
import os
import unittest
from pathlib import Path

import main


class MediaTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = main.load_all_data()
        cls.media = main.LazyMediaProcessor(main.DATASET_DIR, cls.data["images"], cls.data["voice_notes"])

    def test_media_boundaries(self):
        self.assertIsNone(self.media._local_file("../README.md", "audio"))
        self.assertIsNone(self.media._local_file("media/images/img_001.jpg", "audio"))
        self.assertIsNone(self.media._local_file(None, "audio"))
        self.assertIsNotNone(self.media._local_file("media/audio/vn_001.mp3", "audio"))

    @unittest.skipUnless(os.getenv("ROUTER_WHISPER_DIR"), "local Whisper weights required")
    def test_real_recordings(self):
        for recording in sorted(Path(main.DATASET_DIR, "media/audio").glob("*.mp3")):
            with self.subTest(recording=recording.name):
                self.assertTrue(self.media.get_voice_text(recording.stem))
        text = self.media.get_voice_text("vn_002")
        self.assertTrue(main.has_affirmed_phrase(text, main.MEDICAL + ("call now",)))

    @unittest.skipUnless(os.getenv("ROUTER_OCR") == "tesseract", "Tesseract mode required")
    def test_real_image(self):
        self.assertTrue(self.media.get_image_text("img_001"))
