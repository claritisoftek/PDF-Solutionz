# Common application resources

Both native applications read [features.json](features.json) at startup. Stable IDs dispatch to the platform implementations. Labels and group order drive the searchable tool library. The two theme maps define canvas, text and action colors. New tools need a handler and tests on each platform.

[materialize.py](materialize.py) copies the catalog and [OOXML templates](office.json) into each build and selects the presentation master, theme and layouts from the synthetic PowerPoint fixture. The builder excludes the fixture slides and their text.

[Cases](cases.json) cover page order, invalid ranges, positioning, signing examples, Office text and synthetic password inputs. The three [Office samples](fixtures/) were created with python-docx, openpyxl and python-pptx. The signing tests create disposable self-signed identities locally.

Run `python3 shared/verify.py` from the repository root to check the catalog, contrast and sample archives. Run the [Windows tests](../windows/tests/) and [Android suite](../android/tests/) for the feature implementations.

## Cross-platform checks

Use only folders produced by the test suites. The PDFs, signing examples and spreadsheets must be the synthetic fixtures. The optional Android harness embeds the selected test files in its test-only APK.

1. Run the Windows smoke and extended suites. Copy the results directory to the Android build machine.
2. After installing the Android app, run `bash tests/run.sh /absolute/path/to/windows-results` from the Android folder to exercise seven Windows exports. Run `bash tests/run.sh` without arguments to run the full Android suite.
3. Pull the Android outputs with `adb pull /sdcard/Android/data/app.pdfsolutionz.offline/files/checks android-checks`. Run `windows/tests/read_android.py` with the Windows app’s private Python interpreter, passing the copied checks directory as its only argument.
