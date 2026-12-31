# Security

This bridge runs privileged hooks on devices you control. It is not affiliated with WhatsApp, Google, microG, or Vector. One successful setup is not a security audit or a compatibility guarantee.

## Safe operation

- Use only accounts and devices you own or are authorized to administer.
- Keep classic ADB confined to a trusted network. Never expose it to the Internet.
- Approve only expected ADB clients. Keep bridge tokens and ADB identities private.
- The source requires microG, root, and Vector. Target root injection or Vector executes inside privileged application processes.
- Stop sessions when pairing completes. Do not bypass account approval or application caller checks.
- Do not factory-reset, clear app data, or remove existing pairings without explicit informed consent.

## Reporting

Do not post credentials, session tokens, ADB private keys, linking codes, account data, message payloads, or unredacted device logs in public issues. Base64 payloads are still sensitive.

Once a GitHub repository is created, use its private vulnerability-reporting facility if enabled. Until a private reporting channel exists, do not disclose exploit details publicly; contact the repository owner through an agreed private channel. No reporting address or response-time promise is established yet.

Reports should include versions, target method, sanitized failure phase/exception class, and reproducible steps that do not require sharing an account or destroying a working pairing.
