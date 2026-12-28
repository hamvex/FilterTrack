# Contributing to FilterTrack

Reports in Persian or English are welcome. Use the issue form for reproducible errors. Please use synthetic addresses such as 192.0.2.1 and 2001:db8::1 in examples. Redact notifications, public and local IPs, SIM identifiers, APNs and cell information before sharing any screenshot. Never upload a personal JSON export.

## Pull requests

1. Describe the user-visible problem and how to reproduce it.
2. Keep IPv4 and IPv6 results separate. Preserve the distinction between unknown results and zero successful requests.
3. Run the [local test suite](docs/README.en.md#tests) and the standalone build. Use simulated inputs for radio tests. Document any device checks separately.
4. For UI changes, include a Persian RTL screenshot with synthetic data. For changes to requests or permissions, update both the in-app disclosure and [privacy notes](docs/privacy.md).

Never commit a signing key, credentials, personal reports, generated APKs or device logs. Third-party code and assets retain their respective licenses.
