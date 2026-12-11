# Foodie Time's build, adapted from Heartrate Time's and Matrix Time's. make help lists the
# targets and the variables.
#
# CIQ_HOME and SDK_BIN are macOS defaults read from the SDK manager's own pointer, so they
# follow whichever SDK is selected there and no version is written down here; on Linux (CI), or
# for a pinned SDK, pass SDK_BIN=/path/to/sdk/bin.
## The SDK manager's directory: SDK_BIN's default, and the devices sideload knows
CIQ_HOME ?= $(HOME)/Library/Application Support/Garmin/ConnectIQ
# Trailing slashes are stripped in the shell: make's own text functions split on whitespace,
# which the macOS path contains.
## The Connect IQ SDK's bin directory, for every target that runs the SDK locally
SDK_BIN  ?= $(shell sed -e 's:/*$$::' "$(CIQ_HOME)/current-sdk.cfg" 2>/dev/null)/bin
# Beside the main checkout, resolved through git's common directory, which is the main
# checkout's .git from any worktree, where a plain ../ would point inside the repository.
MAIN_CHECKOUT := $(shell d=$$(git rev-parse --path-format=absolute --git-common-dir 2>/dev/null) && dirname "$$d")
## The developer key every local build signs with
DEV_KEY  ?= $(if $(MAIN_CHECKOUT),$(MAIN_CHECKOUT),.)/../garmin-keys/developer_key
## The product to build for, one of the manifest's
DEVICE   ?= epix2pro47mm

# Which edition. It picks the jungle, the manifest (and so the application id) and the output
# name, so they never overwrite each other. The development build is the default, so a slip never
# builds a store edition. From the command line only: an EDITION exported in the shell would otherwise
# silently build another app.
## dev, the development build, lite, the free edition, or premium, the paid one
EDITION ?= dev
ifneq ($(findstring environment,$(origin EDITION)),)
  override EDITION := dev
endif
# The watch logs to this file only if it is there, so sideload creates it. The development build's
# alone; emptied here so that one set in the shell does not reach a store edition.
DEVICE_LOG :=
ifeq ($(EDITION),lite)
  MANIFEST := manifest.xml
  APP := FoodieTime
else ifeq ($(EDITION),premium)
  MANIFEST := manifest-premium.xml
  APP := FoodieTimePremium
else ifeq ($(EDITION),dev)
  MANIFEST := manifest-dev.xml
  APP := FoodieTimeDev
  DEVICE_LOG := $(APP).TXT
else
  $(error EDITION must be dev, lite or premium, not "$(EDITION)")
endif
# The edition's jungle comes last, always: it appends its exclusions (monkey.jungle).
JUNGLES := monkey.jungle;$(EDITION).jungle
OUTPUT  := $(APP).prg
## 1 builds a release .prg, as export does: no debug information, comparable byte for byte
RELEASE ?=
# Held in a variable so that make -n does not run the sub-make.
SUBMAKE := $(MAKE)

# The edition's version, read from its manifest, the one record of it: MAJOR.MINOR.PATCH from
# exactly one <iq:application> tag, or nothing, which every build refuses.
override APP_VERSION = $(shell tr '\n\r\t' '   ' < "$(MANIFEST)" \
  | grep -oE '<iq:application[[:space:]][^>]*>' \
  | awk '{ tag = $$0 } END { if (NR == 1) print tag }' \
  | sed -nE 's/.*[[:space:]]version="((0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*))".*/\1/p')
## The directory export writes the bundle to
EXPORT_DIR ?= export
EXPORT = $(EXPORT_DIR)/$(APP)-$(APP_VERSION).iq
# monkeyc names the .prg files inside a bundle after the bundle, so it is built as <app>.iq
# here and renamed after.
EXPORT_STAGE = $(EXPORT_DIR)/.stage/$(APP)
# An app cannot read its own version, nor the commit it was built from; the
# development build's menu shows both. So every build first writes both into a string resource,
# which the edition's jungle puts after the fallbacks in resources/strings. The commit, not the
# day, so that a build is a function of its commit: the first seven hex digits of HEAD, with
# -dirty after it when the tree differs. safe.directory because CI's container jobs run as
# another user than the checkout's owner.
#
# APP_COMMIT can be given on the command line, so recipes read it from the environment and check
# its shape with case, which matches the whole value. The stamp is written beside its place and
# renamed into it, so that parallel recipes never compile a half-written one.
STAMP := $(EDITION)/resources-stamp/strings/stamp.xml
GIT := git -c safe.directory="$(CURDIR)"
APP_COMMIT := $(shell commit=$$($(GIT) rev-parse HEAD 2>/dev/null | cut -c1-7); \
  test -z "$$commit" || { test -z "$$($(GIT) status --porcelain 2>/dev/null)" && echo "$$commit" || \
  echo "$$commit-dirty"; })
export APP_COMMIT
# Spelt out: a range such as [a-f] matches capitals too in some locales, macOS's among them.
HEXDIGIT := [0123456789abcdef]
HEX := $(HEXDIGIT)$(HEXDIGIT)$(HEXDIGIT)$(HEXDIGIT)$(HEXDIGIT)$(HEXDIGIT)$(HEXDIGIT)
define stamp
@test -n "$(APP_VERSION)" || { echo "No MAJOR.MINOR.PATCH application version found in $(MANIFEST)."; exit 1; }
@test -n "$$APP_COMMIT" || { echo "No git commit to stamp into the build: build from a git checkout."; exit 1; }
@case "$$APP_COMMIT" in $(HEX) | $(HEX)-dirty) ;; *) \
  echo "APP_COMMIT must be seven hex digits, with -dirty or not, not \"$$APP_COMMIT\"."; exit 1 ;; esac
@mkdir -p $(dir $(STAMP)) && printf '%s\n' \
  '<!-- Written by make before every build; see STAMP in the Makefile. -->' \
  '<resources>' \
  '    <string id="AppVersion">$(APP_VERSION)</string>' \
  "    <string id=\"AppCommit\">$$APP_COMMIT</string>" \
  '</resources>' > $(STAMP).$$$$ && mv -f $(STAMP).$$$$ $(STAMP)
endef

MONKEYC   = "$(SDK_BIN)/monkeyc"
MONKEYDO  = "$(SDK_BIN)/monkeydo"
CONNECTIQ = "$(SDK_BIN)/connectiq"

# Checked in the recipes, not at parse time, so clean, check and help work without an SDK.
define require_sdk
@test -x "$(SDK_BIN)/monkeyc" || { \
  echo "Connect IQ SDK not found at \"$(SDK_BIN)\"."; \
  echo "Open the SDK manager and select an SDK, or override:"; \
  echo "  make $@ SDK_BIN=/path/to/sdk/bin"; \
  exit 1; }
endef

define require_key
@test -f "$(DEV_KEY)" || { \
  echo "No developer key at \"$(DEV_KEY)\"."; \
  echo "Pass its path:  make $@ DEV_KEY=/path/to/developer_key"; \
  exit 1; }
endef

# -w: warn, -y: private key, -d: device, -f: jungle files, -o: output. export packages every
# product in the manifest (-e, no -d) and strips debug information (-r).
BUILD_FLAGS  := -w -y "$(DEV_KEY)" -d $(DEVICE) -f "$(JUNGLES)" $(if $(RELEASE),-r,)
TEST_FLAGS   := -w -y "$(DEV_KEY)" -d $(DEVICE) -f "$(JUNGLES)" --unit-test
EXPORT_FLAGS := -e -r -w -y "$(DEV_KEY)" -f "$(JUNGLES)"

.PHONY: all build sim run test sideload phone phone-test phone-install export fonts font-sources check-fonts frames check-burn-in icons check-icons \
        check check-manifests check-store test-sideload test-phone \
        check-ttf2bmp check-garmin-font-scaler clean help check-help

## The default: build [DEVICE EDITION DEV_KEY]
all: build

## Build the .prg for DEVICE and EDITION [DEVICE EDITION DEV_KEY RELEASE]
build:
	$(require_sdk)
	$(require_key)
	$(stamp)
	@echo "Building $(EDITION) for $(DEVICE)..."
	@$(MONKEYC) $(BUILD_FLAGS) -o $(OUTPUT)
	@echo "Build complete: $(OUTPUT)"

# The simulator is shared with other sessions: one that answers is used, whoever started it;
# one is started only when none answers; none is ever stopped here (tools/sim.sh).
## Start the simulator unless one answers on ports 1234 to 1238
sim:
	$(require_sdk)
	@tools/sim.sh start $(CONNECTIQ)

## Build and load into the simulator (stays attached; Ctrl-C to stop) [DEVICE EDITION DEV_KEY]
run: build sim
	@$(MONKEYDO) $(OUTPUT) $(DEVICE)

# monkeydo exits 1 whether the suite passes or fails, so its status carries nothing: the summary
# line in the first column, "PASSED (passed=N, ...)", is the signal. The output is streamed
# through tee, so a slow run shows where it is. One edition at a time: there is one simulator.
## Run the (:test) functions in the simulator [DEVICE EDITION DEV_KEY]
test:
	$(require_sdk)
	$(require_key)
	$(stamp)
	@echo "Running the $(EDITION) unit tests on $(DEVICE)..."
	@mkdir -p gen
	@$(MONKEYC) $(TEST_FLAGS) -o test_build.prg
	@$(SUBMAKE) --no-print-directory sim
	@$(MONKEYDO) test_build.prg $(DEVICE) -t 2>&1 | tee gen/test.log; \
	  grep -qE '^PASSED \(' gen/test.log || { echo "Unit tests did not report PASSED."; exit 1; }

# make sideload does not give up on a watch that is slow to show up: one just plugged in or
# restarted can take tens of seconds to offer MTP, and the first access can fail.
## Seconds sideload waits for a watch to appear
WAIT    ?= 300
## Seconds between sideload's looks for a watch
EVERY   ?= 5
## Attempts at detecting the watch, and at installing
TRIES   ?= 6
## Seconds before the second attempt, doubled each time
BACKOFF ?= 5

# The device is read off the watch rather than assumed: a .prg built for another product
# installs without complaint and fails once the watch runs it. An explicit DEVICE must be the
# watch identified, or, if the watch answers but cannot be identified, is built for as asked.
## Build for the connected watch, or for DEVICE if it cannot be identified, and copy it over USB, retrying with backoff (MTP; brew install libmtp) [DEVICE EDITION DEV_KEY WAIT EVERY TRIES BACKOFF CIQ_HOME]
sideload:
	$(require_sdk)
	$(require_key)
	@tools/sideload.sh wait "$(WAIT)" "$(EVERY)" || exit 1
	@n=1; gap=$(BACKOFF); asked=; test "$(origin DEVICE)" = file || asked="$(DEVICE)"; \
	while :; do \
	  watch=$$(CIQ_HOME="$(CIQ_HOME)" tools/sideload.sh detect) && rc=0 || rc=$$?; \
	  test $$rc -ne 0 || break; \
	  if [ $$rc -ne 2 ] && [ -n "$$asked" ]; then watch=; break; fi; \
	  test $$n -lt $(TRIES) || { echo "The watch did not answer after $(TRIES) attempts."; exit 1; }; \
	  echo "Detect attempt $$n of $(TRIES) failed; trying again in $${gap}s."; \
	  sleep $$gap; n=$$((n+1)); gap=$$((gap*2)); \
	done; \
	if [ -z "$$watch" ]; then \
	  watch=$$asked; \
	  echo "Building for DEVICE=$$watch as asked; the watch could not confirm it."; \
	elif [ -n "$$asked" ] && [ "$$watch" != "$$asked" ]; then \
	  echo "DEVICE=$$asked was asked for, but the watch is a $$watch."; \
	  echo "A .prg built for another product fails on the watch, not at install time,"; \
	  echo "so this is refused. Drop DEVICE to build for the watch."; \
	  exit 1; \
	else \
	  echo "Watch detected: $$watch"; \
	fi; \
	grep -q '<iq:product id="'"$$watch"'"/>' $(MANIFEST) || { echo "$(MANIFEST) does not list $$watch."; exit 1; }; \
	$(SUBMAKE) --no-print-directory build DEVICE=$$watch || exit 1; \
	n=1; gap=$(BACKOFF); \
	until tools/sideload.sh install $(OUTPUT); do \
	  test $$n -lt $(TRIES) || { echo "Install failed after $(TRIES) attempts."; exit 1; }; \
	  echo "Install attempt $$n of $(TRIES) failed; trying again in $${gap}s."; \
	  sleep $$gap; n=$$((n+1)); gap=$$((gap*2)); \
	done; \
	test -n "$(DEVICE_LOG)" || exit 0; \
	n=1; gap=$(BACKOFF); \
	while :; do \
	  tools/sideload.sh log "$(DEVICE_LOG)" && rc=0 || rc=$$?; \
	  test $$rc -ne 0 || break; \
	  test $$rc -eq 2 || { echo "$(OUTPUT) is installed, but its device log was not created (above)."; exit 1; }; \
	  test $$n -lt $(TRIES) || { \
	    echo "$(OUTPUT) is installed, but the watch did not answer the device log step after $(TRIES) attempts."; exit 1; }; \
	  echo "Device log attempt $$n of $(TRIES) found no watch; trying again in $${gap}s."; \
	  sleep $$gap; n=$$((n+1)); gap=$$((gap*2)); \
	done

# The store bundle: one signed .iq with a .prg for every product the manifest names. The old
# bundle is deleted before the build, so a failed one cannot leave it at the path an upload is
# taken from. monkeyc's exit status crosses the pipe as a sentinel awk exits with.
EXPORT_STATUS := __monkeyc_status__:

## Build the signed .iq store bundle for EDITION [EDITION DEV_KEY EXPORT_DIR]
export:
	@test -n "$(APP_VERSION)" || { echo "No MAJOR.MINOR.PATCH application version found in $(MANIFEST)."; exit 1; }
	@python3 tools/check-manifests.py >/dev/null || { \
	  echo "The manifests fail make check-manifests: run it for the details."; exit 1; }
	@test "$(EDITION)" != dev || { echo "The development build is sideloaded, never in the store: pass EDITION=lite or EDITION=premium."; exit 1; }
	$(require_sdk)
	$(require_key)
	$(stamp)
	@rm -f "$(EXPORT)"
	@echo "Exporting $(EXPORT) for every product in $(MANIFEST)..."
	@rm -rf "$(EXPORT_STAGE)" && mkdir -p "$(EXPORT_STAGE)"
	@{ $(MONKEYC) $(EXPORT_FLAGS) -o "$(EXPORT_STAGE)/$(APP).iq"; echo "$(EXPORT_STATUS)$$?"; } | awk -v s='$(EXPORT_STATUS)' '\
	  (i = index($$0, s)) > 0 { if (i > 1) print substr($$0, 1, i - 1); \
	    status = substr($$0, i + length(s)); fflush(); next } \
	  { print; fflush() } \
	  END { exit status + 0 }'
	@mv "$(EXPORT_STAGE)/$(APP).iq" "$(EXPORT)"
	@echo "Export complete: $(EXPORT)"

# The font tools: ttf2bmp turns a TTF into bitmap fonts, garmin-font-scaler drives it once per
# resolution. Neither comes with the SDK; docs/fonts.md says where they come from.
TTF2BMP_VERSION := 0.3.0
FONT_SCALER_VERSION := 0.3.0
# Exits 1 when $(1)'s version, MAJOR.MINOR.PATCH, is below $(2)'s, or is not one.
version_at_least = awk -v have="$(1)" -v need="$(2)" 'BEGIN { \
  if (have !~ /^[0-9]+\.[0-9]+\.[0-9]+$$/) exit 1; split(have, h, "."); split(need, n, "."); \
  for (i = 1; i <= 3; i++) { if (h[i] + 0 != n[i] + 0) exit (h[i] + 0 < n[i] + 0) } }'
# $(1) the command, $(2) its lowest version.
define require_tool
@have=$$($(1) --version 2>/dev/null | head -n 1 | sed -nE 's/.*[ v]([0-9]+\.[0-9]+\.[0-9]+).*/\1/p'); \
  $(call version_at_least,$$have,$(2)) || { \
  echo "make $@ needs $(1) $(2) or newer on PATH; found $${have:-none} (docs/fonts.md)."; exit 1; }
endef

## Check that PATH has ttf2bmp, new enough for the fonts
check-ttf2bmp:
	$(call require_tool,ttf2bmp,$(TTF2BMP_VERSION))
	@echo "$$(ttf2bmp --version | head -n 1) at $$(command -v ttf2bmp)."

## Check that PATH has garmin-font-scaler, new enough for the fonts
check-garmin-font-scaler:
	$(call require_tool,garmin-font-scaler,$(FONT_SCALER_VERSION))
	@echo "$$(garmin-font-scaler --version) at $$(command -v garmin-font-scaler)."

# The typeface, from Google Fonts at a pinned commit, held to its SHA-256.
GOOGLE_FONTS_COMMIT := 8b0a1d0f5983c89bc2b93f1b5fb55f9e252744b5
BARLOW_SHA256 := 7b619d14bc2327509a9ef32b0890f709626f7ecc9ff61191c2a4314c5499d2d9
BARLOW_URL := https://raw.githubusercontent.com/google/fonts/$(GOOGLE_FONTS_COMMIT)/ofl/barlowcondensed

## Download the typeface and its licence again, at the pinned commit
font-sources:
	@tmp=$$(mktemp -d) || exit 1; trap 'rm -rf "$$tmp"' EXIT; \
	curl -fsSL -o "$$tmp/font.ttf" "$(BARLOW_URL)/BarlowCondensed-SemiBold.ttf" && \
	curl -fsSL -o "$$tmp/OFL.txt" "$(BARLOW_URL)/OFL.txt" || { echo "Download failed."; exit 1; }; \
	got=$$(openssl dgst -sha256 "$$tmp/font.ttf" | sed 's/.* //'); \
	test "$$got" = "$(BARLOW_SHA256)" || { echo "BarlowCondensed-SemiBold.ttf has SHA-256 $$got, not the pinned one."; exit 1; }; \
	mv "$$tmp/font.ttf" fonts/BarlowCondensed-SemiBold.ttf && mv "$$tmp/OFL.txt" fonts/OFL-BarlowCondensed.txt
	@echo "BarlowCondensed-SemiBold.ttf and OFL-BarlowCondensed.txt are Google Fonts' at $(GOOGLE_FONTS_COMMIT)."

# fonts/ holds the typeface and garmin-font-scaler's configuration, on no resource path; the
# scaler writes every resources-<family>/fonts/ from it, and fonts.md. tools/smooth-fonts.py then
# puts the bitmaps' smooth edges where monkeyc looks for them, and docs/fonts.md's table is copied
# from fonts.md.
## Regenerate the bitmap fonts, fonts.md, fonts.sha256 and docs/fonts.md's size table (needs ttf2bmp and garmin-font-scaler) [GRAPHICS_VENV]
fonts:
	$(call require_tool,ttf2bmp,$(TTF2BMP_VERSION))
	$(call require_tool,garmin-font-scaler,$(FONT_SCALER_VERSION))
	@rm -f resources-*/fonts/*.fnt resources-*/fonts/*.png
	@garmin-font-scaler --resources-dir . --fonts-subdir fonts --table fonts.md
	@"$(GRAPHICS_VENV)/bin/python" tools/smooth-fonts.py resources-*/fonts/*.png
	@python3 tools/check-font-config.py --write

# Pure Python, no SDK and no font tools, so it runs on a bare clone (with Git LFS).
## Check that the fonts agree with their configuration, the demo's size and docs/fonts.md
check-fonts:
	@echo "Checking the fonts..."
	@python3 tools/check-font-config.py

# The images of the face: garmin-graphics-generator builds and runs it in the container CI uses.
# The image is pinned by digest here and in .github/workflows.
IMAGE := ghcr.io/wkusnierczyk/connectiq-tester@sha256:43c0f915cf5dbb721c87dabf36bcb0109ce33d42414e05c9472b53bc0b14914e
## garmin-graphics-generator's virtual environment
GRAPHICS_VENV ?= $(HOME)/.local/share/venvs/garmin-graphics-generator
## The states frames draws, all without one (tools/make-frames.py names them)
FRAMES ?=

## Draw every state of the face on DEVICE into gen/frames, and a sheet of them all (needs Docker) [DEVICE FRAMES GRAPHICS_VENV]
frames:
	@"$(GRAPHICS_VENV)/bin/python" tools/make-frames.py --device $(DEVICE) --tool "$(GRAPHICS_VENV)/bin/garmin-graphics-generator" $(FRAMES)

## Simulate a day of always-on against the burn-in protector's limits (needs Docker) [GRAPHICS_VENV]
check-burn-in:
	@$(SUBMAKE) --no-print-directory frames DEVICE=epix2pro47mm FRAMES=always-on
	@"$(GRAPHICS_VENV)/bin/python" tools/aod-burnin-sim.py

# The launcher icons: their size is a per-device property, so the icons and the per-product
# mapping in monkey.jungle are generated from the manifest and the device definitions.
ICONS_TOOL = "$(GRAPHICS_VENV)/bin/garmin-graphics-generator" icons --readme docs/graphics.md \
  --readme-anchor 'Each supported product is mapped to the icon its device asks for'

## Regenerate the launcher icons, their mapping in monkey.jungle and docs/graphics.md's table [GRAPHICS_VENV]
icons:
	@$(ICONS_TOOL) -R tools/launcher_icon.py

## Check the launcher icons, their mapping, and their pixels against the renderer [GRAPHICS_VENV]
check-icons:
	@$(ICONS_TOOL) --check
	@"$(GRAPHICS_VENV)/bin/python" tools/launcher_icon.py

## Check that the manifests carry their pinned ids and agree on everything else
check-manifests:
	@echo "Checking the manifests..."
	@python3 tools/check-manifests.py

## Check that Lite's and Premium's release .prg are the same without the files that are not theirs [DEVICE DEV_KEY]
check-store:
	$(require_sdk)
	$(require_key)
	@SDK_BIN="$(SDK_BIN)" DEV_KEY="$(DEV_KEY)" tools/check-store-invariant.sh $(DEVICE)

## Test the device log step of tools/sideload.sh against a made-up watch
test-sideload:
	@echo "Testing the device log step of sideload..."
	@python3 tools/test-sideload.py

## Test tools/phone.sh, which finds the phone phone-install installs on, against a made-up adb
test-phone:
	@echo "Testing how phone-install finds the phone..."
	@python3 tools/test-phone.py

# Every check that needs no SDK, so it runs on a bare clone.
## Run the consistency checks: the manifests, the fonts, the tests of the tools, and the help
check: check-manifests check-fonts test-sideload test-phone check-help

# The phone app, in phone/: a Gradle build of its own, which needs the Android SDK and not Garmin's.
PHONE_APK := phone/app/build/outputs/apk/debug/app-debug.apk
## Seconds phone-install waits for a phone
PHONE_WAIT ?= 60
## The phone phone-install installs on when several are connected: its serial, or <address>:<port>
PHONE ?=

## Build the Android phone app (needs a JDK, 17 or newer, and the Android SDK in ANDROID_HOME)
phone:
	cd phone && ./gradlew :app:assembleDebug
	@echo "Build complete: $(PHONE_APK)"

## Run the phone app's tests and Android's lint
phone-test:
	cd phone && ./gradlew test :app:lintDebug

## Build the phone app and install it on the phone, on USB or Wi-Fi debugging; with none there, restarts adb once [PHONE PHONE_WAIT]
phone-install: phone
	@command -v adb >/dev/null || { echo "adb is not on PATH: it is in the Android SDK's platform-tools."; exit 1; }
	@serial=$$(tools/phone.sh pick $(PHONE_WAIT) $(PHONE)) && echo "Installing on $$serial" && adb -s "$$serial" install -r $(PHONE_APK)

## Remove build output
clean:
	@rm -rf FoodieTime*.prg FoodieTime*-settings.json test_build* *.debug.xml gen/ internal-mir/ external-mir/ export/ bin/ \
	  lite/resources-stamp premium/resources-stamp dev/resources-stamp
	@echo "Clean complete."

## List the targets and the variables
help:
	@python3 tools/make-help.py Makefile \
	  $(foreach v,$(shell python3 tools/make-help.py Makefile --variables),'$(v)=$(subst ','\'',$($(v)))')
	@test -x "$(SDK_BIN)/monkeyc" || echo "No Connect IQ SDK at SDK_BIN: the targets that run the SDK locally need one."

## Check that every target and variable has help
check-help:
	@echo "Checking the help..."
	@python3 tools/make-help.py Makefile --check
