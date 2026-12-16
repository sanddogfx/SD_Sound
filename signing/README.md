# Release signing key

`release.p12` is the PKCS12 keystore (alias `sdsound`) used to sign every release, so in-app
updates install over the previous version. It is encrypted with a strong random password that
lives only in the repository secret `KEYSTORE_PASSWORD` (store and key password are the same).
Without that password the file is useless.
