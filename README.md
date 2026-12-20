# Bharosa APK, split for hosting

`bharosa-main-voices-20dec.apk` (main b276362, voices built in), split into parts under GitHub's 100 MB file limit.
The website build (website/scripts/fetch-apk.mjs) downloads these parts, joins them in order and checks the SHA-256 below before serving the APK.

Whole APK: 232760958 bytes, SHA-256 972dcbe243604c73a37f5a8699c31794b5530b85353bc83c4b7b000e4e1c5f88

Join by hand: `cat bharosa.apk.part0 bharosa.apk.part1 bharosa.apk.part2 bharosa.apk.part3 > bharosa.apk`
