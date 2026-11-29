# Security Policy

AVEN is an early-stage project and is not yet a production service.

## Reporting a vulnerability

Please do not publish exploit details, credentials, personal data or unpatched vulnerabilities in public issues. For this private repository, contact the repository owner through a private GitHub channel and include:

- affected component and version/commit;
- concise impact description;
- reproducible steps or proof of concept;
- suggested mitigation, if known.

Do not test against systems or accounts you do not own or have explicit permission to test.

## Security baseline

- Keep secrets in environment variables or a dedicated secret manager.
- Never expose Supabase service-role credentials in client apps.
- Use database Row Level Security (RLS) and test both allowed and denied access.
- Validate input and authorize every sensitive server-side action.
- Apply rate limits and abuse controls to authentication, messaging and discovery.
- Minimise personal data and define retention/deletion behaviour.
- Use TLS in transit and managed encryption at rest.
- Do not claim end-to-end encryption unless it is actually implemented and independently reviewed.

A production security policy, incident response plan and coordinated disclosure process must be completed before public launch.
