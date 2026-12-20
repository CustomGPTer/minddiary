<p align="center"><img src="screens/minddiary-icon.svg" width="96" height="96" alt="Mind Diary icon"></p>

<h1 align="center">Mind Diary</h1>

<p align="center"><b>Private CBT thought diary.</b><br>A free Android app. No adverts, no tracking, no internet access.</p>

<p align="center"><a href="https://torusapps.com/minddiary/"><b>Download Mind Diary APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/minddiary/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/minddiary-1.webp" width="220" alt="Mind Diary screen 1"> <img src="screens/minddiary-2.webp" width="220" alt="Mind Diary screen 2"> <img src="screens/minddiary-3.webp" width="220" alt="Mind Diary screen 3"></p>

## Open source

Mind Diary is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`MindDiary/`](MindDiary/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains what it protects against and how.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds Mind Diary from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on Mind Diary by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

JDK 21 and the Android SDK:

```
cd MindDiary
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease
python3 ../.github/verify_apk.py MindDiary.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

Without the signing files the build is left unsigned. The last line compares your build with an APK downloaded from torusapps.com or the Releases page.

## About Mind Diary

Mind Diary is a private CBT thought diary: catch a thought in seconds, write a full thought record, weigh the evidence, and check what really happened to the things you feared. Everything stays on the phone, encrypted. No internet permission.

### Writing

- **Three ways to write:** Quick thought, Thought record, or a Deep dive with every step.
- **Feelings wheel and body map:** Find the word for a feeling and where you feel it, then rate it.
- **Thinking traps:** Twelve common traps, with suggestions as you type.

### Seeing the truth

- **What really happened:** Fears you wrote down are checked on a date you pick.
- **Honest insights:** Wins first, then patterns, before-and-after ratings and the thoughts that helped most.
- **Coping cards and wins:** Your own fairer thoughts and everything you've got through, in one place.

### Support

- **Ten short lessons:** The ideas behind CBT in plain words, with one small thing to try.
- **Weekly questions:** Optional PHQ-9 and GAD-7, off unless you turn them on.
- **Report for your therapist:** A clear PDF made on the phone, with the entries you choose.

## Download the Mind Diary APK

- **Official download:** [torusapps.com/minddiary](https://torusapps.com/minddiary/), with the app's screens, release notes and privacy X-ray.
- **From GitHub:** the APK is attached to each release on the [Releases page](https://github.com/CustomGPTer/minddiary/releases).
- **Needs:** Android 10 or later. **Works on:** phones, tablets, foldables.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | No |

Full details: [privacy policy](https://torusapps.com/minddiary/privacy/) and [terms of use](https://torusapps.com/minddiary/terms/).

---

Mind Diary is developed by Jonathan Jackson and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.
