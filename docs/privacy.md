# Privacy

During a user-started session the app makes direct HTTPS requests to telegram.org, www.instagram.com, www.youtube.com, example.com and www.wikipedia.org. These sites see your public address and your provider may see the connections. A 200–399 response counts as reachability. Both IP families are probed in parallel. The selected family determines automatic stopping. This does not prove app functionality or the cause of a connection failure.

Up to 500 test summaries are stored on-device with time, duration, network type, IP family and response codes. Settings allows deletion. No analytics or report upload. Existing 1.3 records share this limit and may contain additional network information. The optional Shizuku service requests airplane-mode changes on the device. Phone permission checks active calls. No location permission is requested.

By default, tests also contact api.ipify.org and api6.ipify.org in parallel for public addresses. Disable public IP recording in Settings to skip these requests. Only responses available before test completion are retained. History can include operator, network session, signal, DNS configuration, public IPs, probe timings and errors. The optional ISP/ASN lookup sends the displayed address to ipapi.co after confirmation. The lookup result is transient. JSON exports and shared reports can contain sensitive network details.
