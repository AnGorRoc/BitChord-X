# Benchmark module

Measures BitChord the way users get it and records the baseline profile it ships with.
It drives the `benchmark` build of `:app` (R8, not debuggable, own package, debug-signed),
so it installs next to the dev and prod apps without replacing either.

## Run

A physical phone or emulator with a real GPU, **API 33+** for the profile generator, signed in
(a first-launch screen has nothing to scroll). Leave it unplugged from charging if you can and
keep the screen on.

```
./gradlew :benchmark:connectedDevBenchmarkAndroidTest
```

Results are printed in the Gradle output and written under `benchmark/build/outputs/`.

| Test | Measures |
| --- | --- |
| `StartupBenchmark.startupNoCompilation` | Cold start with nothing compiled: the floor. |
| `StartupBenchmark.startupWithProfile` | Cold start with only what `baseline-prof.txt` compiles: what users get. |
| `StartupBenchmark.startupFullyCompiled` | Cold start fully compiled: the ceiling. |
| `ScrollBenchmark.*` | Frame times flinging the first screen's list, with and without the profile. |

Run one with `-Pandroid.testInstrumentationRunnerArguments.class=com.music.bitchord.benchmark.StartupBenchmark`.

## Replace the wildcard profile with a recorded one

`app/src/main/baseline-prof.txt` marks the whole package for ahead-of-time compilation. A
recorded profile covers only what the start and the first scroll run.

```
./gradlew :benchmark:connectedDevBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.music.bitchord.benchmark.BaselineProfileGenerator
```

The generator logs where it left the profile on the device (`…-baseline-prof.txt` under
`/sdcard/Android/media/com.dev.bitchord.benchmark/additional_test_output/`). Pull it with `adb pull`
and copy it over `app/src/main/baseline-prof.txt`. Then run `StartupBenchmark` again and keep the
recorded profile only if `startupWithProfile` is at least as fast as before.

Before swapping, record the numbers of the wildcard profile first: it is the baseline to beat.

## Cost of opening the song cache

`CacheOpenCostTest` builds caches of 0, 250, 1000 and 3000 songs and times the same steps
`AudioCache.init` takes (open the `SimpleCache`, walk its keys). Results go to logcat:

```
./gradlew :benchmark:connectedDevBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.music.bitchord.benchmark.CacheOpenCostTest
adb logcat -d -s CacheOpenCost:I
```

Measured on an SM-S721B: 12 ms empty, 38 ms at 250 songs, 85 ms at 1000, 175 ms at 3000.
