# Telos Camera

![Telos Camera](https://raw.githubusercontent.com/koukomin/Telos-Launcher/main/docs/public/img/telos-development-24-camera.webp)


<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:41e70277267c6414c0c2ae2343915685f88360c8c5841c68714e8edb0e5b4925 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:ee4310eceb1b48cc44bcb0d8a76835b32f43f23745d7ead00a222cfec0c9070b -->

Camera opens a native Telos viewfinder. Photos and videos are captured inside Telos using CameraX. Its dark controls include a mode strip, zoom, camera switch, gallery and an orange photo shutter. The controls sit beside the preview in landscape and below it in portrait. If camera access is denied, its permission screen offers Android app settings as well as the permission request.

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:f916ad66a99e345b1838bbb697afe9b17a2031179aaddaa185e406c4c47270de -->

The gallery button opens the Photos tab in Telos Viewer. If Viewer is switched off, it opens an available Android gallery instead.

## Capture

<!-- /coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:6a69ef13ce20f0f23e5175458f0d6c3e60481d0d6447af544ed253490c4fd853 -->

- Photo: JPEG, PNG or WebP, saved in Pictures/Telos. Capture settings include 4:3, 16:9, 1:1 and **Full screen**. Full screen fills the camera area behind translucent controls and center crops the saved photo to the viewfinder shape without stretching it.
- Photo filters are shared with Telos Viewer. **High** resolution requests more sensor detail when CameraX and the selected camera can provide it. Re-encoded photos are sampled before processing to limit memory. A plain JPEG with metadata enabled can retain its native dimensions.
<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:2d80a029464fed359519d396c74cfcba9e3248b8842e1c7ffda7276b0f787a0f -->

- **Watermark** is off by default. Enable it in Capture settings to add **Telos Camera** to the lower right of new photos, or type your own text. Filters, framing and the watermark apply to JPEG, PNG and WebP still photos. RAW, panoramas, PDF scans and video use their own capture settings.
- **Super Macro** uses close focus on cameras that report macro autofocus. **StarBurst** adds rays to isolated bright lights. **Tilt-Shift** blurs above and below a focus band; tap the viewfinder to move it. StarBurst and Tilt-Shift appear in the saved photo.

<!-- /coderabbit-ai-generated:v1 -->
- Standard JPEG can retain its camera metadata. When JPEG pixels are cropped, filtered or stamped, Telos carries over standard camera tags and any location you allowed, and normalizes orientation. PNG and WebP do not copy capture metadata.
- Video: choose from the available resolution and frame rate options, 16:9 or cinematic 21:9 framing, and HEVC when supported by the camera and encoder. CameraX can select a lower compatible resolution or a different actual frame rate. Optional microphone audio and torch remain available. Videos are saved in Movies/Telos. Leaving the foreground stops recording.

<!-- /coderabbit-ai-generated:v1 -->

- Focus: tap the preview. Zoom: pinch or use the zoom slider. Switch between front and rear cameras with the camera selector.
- Settings: flash, a 3/5/10-second timer, composition grid, live luminance histogram and exposure compensation. The histogram is available in the standard photo mode when the camera supports the additional analysis stream.
<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:1976f6a69e605e331518489112c544550d97119c2d5be8168ba49db73e12bd35 -->

- Manual sensor exposure: ISO and shutter duration controls appear only when the selected camera advertises manual sensor support. For tripod shots, the 8, 15 and 30 second presets appear only when the sensor supports them.

<!-- /coderabbit-ai-generated:v1 -->
- HDR, Portrait and Night: shown only when the selected camera supplies the corresponding CameraX OEM extension. Automatic standard Photo requests CameraX zero-shutter-lag when supported with flash off and falls back to low-latency capture. Pro exposes ISO and shutter duration in the viewfinder on manual-capable cameras. Standard capture otherwise requests lower latency, while High resolution and OEM extension captures request maximum quality. Actual capture timing and HDR processing depend on the device.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:6368b151e3e57323293d4e08da2fbb06b73ed90eae0bba36f99bdfbcc0c05d57 -->

### Creative video

Select **Video**, then open **Capture settings**.

- **Video Portrait** keeps detected people sharp and blurs the background. Person detection runs on the device; footage with no detected person is left sharp.
- **Nightscape Video** brightens shadows and smooths some low light noise in the saved clip. It works with the recorded frames, so it cannot recover details the sensor did not capture.
- **Timelapse** makes silent videos at 5×, 10× or 30×. **Hyperlapse** makes silent videos at 5× with camera stabilization and appears only for lenses that support it. Very short recordings can use a lower speed to keep enough frames to play.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:3726e62709032d59cf1ae618b1e71d3207dd41409fd84cbf46e2638cb9550214 -->

Creative modes save H.264 at up to 1080p and process the clip after recording. Portrait and Nightscape can record up to one minute per clip. Keep Camera in the foreground until saving finishes. Standard Video retains its usual recording settings.

If processing or saving fails, Camera offers the finished clip or original recording for you to save elsewhere or delete. If storage prevents moving the file, recovery is available only while Telos remains running; the cache can be cleared by Android. Leaving Camera during recording or processing still cancels that work.

<!-- /coderabbit-ai-generated:v1 -->

## RAW and panorama

In standard Photo, **Burst ×3 HDR** takes a darker and a brighter JPEG before the reference exposure. It aligns the frames over small translations and blends highlights and shadows when edge agreement is sufficient. Unsupported exposure ranges hide the option. Use it for still scenes with flash off and automatic exposure. Bracketing takes longer than one ZSL shot, and fusion limits the decoded frame size to 3 MP.

Pro offers manual focus (MF) on lenses that report an adjustable focus distance. Turn MF off to restore autofocus. On cameras exposing multiple independently selectable cameras on the same side, the focal-length buttons select a camera; the zoom slider adjusts its zoom ratio.

In photo settings, use **LUT (.cube)** to choose an RGB lookup table for still-image export. Tap again to clear it. Tables must use standard 0–1 input coordinates, 2–33 grid points per channel, and fit in 2 MiB. The table affects the exported image. Android 13 and later also request a live shader preview. The selection lasts for the current camera screen.

<!-- /coderabbit-ai-generated:v1 -->

On cameras advertising RAW capability, the RAW option captures DNG and JPEG through a separate one-shot Camera2 session, then restores the viewfinder. When manual exposure is enabled, the RAW and JPEG pair uses the selected ISO and shutter duration within the active sensor limits. Hardware-dependent RAW behavior requires device testing.

The panorama option assembles 2–8 manually aligned left-to-right captures with 20% overlap. Keep the horizon level and overlap consistently. The bounded local stitcher streams source files, downsamples each to at most 1024 pixels on its longest edge, limits the combined image to 8 MP, and blends seams; it does not perform computer-vision alignment or spherical correction. Original slices remain saved.

## Discreet preview and LAN webcam

Discreet preview blacks out the viewfinder while retaining explicit capture controls. Android's privacy indicators remain visible. Camera use stops with the screen's lifecycle; Telos does not silently record in the background.

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:4f1ea4d768c79867062b7d19c5adb74107e60ecce365741cf16e26f940d4353e -->

Camera releases its preview and stops recording or sharing as soon as its screen leaves the foreground. Return to Camera to reconnect the preview. If the shutter cannot start, the app shows an error so you can try again.

Start IP webcam explicitly in settings to obtain a token-bearing local-network URL. Anyone on that local network with the URL can view its MJPEG feed. Stop it with the matching control. Sharing also stops when Camera leaves the foreground. This is a bounded-resolution LAN feed, not an Internet relay or USB gadget implementation.

<!-- /coderabbit-ai-generated:v1 -->

Optional geotagging adds an available recent location fix to JPEG EXIF only (up to 10 minutes old, accuracy within 500 m). It requests location permission when selected. PNG/WebP and EXIF stripping remove location metadata.

Hidden album saves still images under Telos’s app-specific external Pictures/TelosHidden directory with a .nomedia marker. The gallery does not index it; app uninstallation removes it. RAW and video continue to use their normal destinations. Panorama originals remain in the normal gallery.

Foreground automatic capture can be enabled explicitly for camera-reported face detection (only if supported) or preview luminance changes. Both have a five-second cooldown and stop outside the foreground. Motion detection can react to lighting changes. Android device policy can also impose shutter behavior. No option claims to bypass those restrictions.

## QR, barcodes and document scans

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:c21855115f9a464c705ccd0fb8fa310ceb21735df970d201b2480ea5136a0b9d -->

In the camera mode bar, select **QR / barcode** and aim at the code. It reads QR, Aztec, Data Matrix, PDF417 and common retail barcodes such as EAN, UPC and Code 128. Use the flash button as a torch in low light. Fit opens this mode directly when you scan a product. Standard Photo mode still recognizes codes on cameras that support simultaneous image analysis. Recognition pauses in the background or while a result is open. Copy a result or choose an action after reading it.

<!-- /coderabbit-ai-generated:v1 -->

Choose **Scan to PDF** to capture pages privately, or use the document button to import images. The review screen supports up to 30 pages, reordering, removal, quarter-turn rotation, grayscale and symmetrical horizontal/vertical edge trimming. The crop sliders do not perform perspective correction. Export uses Android’s Save as picker and processes one image at a time at a bounded resolution.

Select **Searchable text (OCR)** for a searchable PDF, or choose an image-only PDF. Up to three recognition languages can be combined, including Greek and English. Pinned Tesseract fast language models download on first use after selection; documents stay on the device. Network access is required for the initial model download. Models are checked against pinned upstream Git blob hashes before use. OCR quality depends on lighting, focus and document layout. Temporary scan sessions are private cache data and may be removed by Android; export important scans promptly. Sessions older than seven days or exceeding the retained-session budget are pruned.

Compilation and emulator tests for image-only multipage PDF and Greek/English searchable PDF passed. Physical camera/OEM behavior has not been verified. At large font sizes or short window heights, capture, import and save use compact labeled icon controls.

In scan mode, open a page’s crop controls and drag its four corners. Choose Original, Grayscale or Monochrome before exporting the ordered pages to PDF. Camera also routes Wi-Fi codes to Android’s network setup, supported source links to Telos Store and product barcodes to Fit’s food search. Web previews and copied web links use Telos URL sanitization.
