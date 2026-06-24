# Google Gemini Setup (FREE)

## Get Gemini API Key (Completely Free)

1. Go to https://aistudio.google.com/app/apikey
2. Click "Create API Key"
3. Copy the key

## Configure Application

Add to `src/main/resources/application-local.properties`:

```properties
github.token=your-github-token
gemini.api.key=your-gemini-api-key
```

## Run Application

```bash
mvn spring-boot:run -Dspring.profiles.active=local
```

## Test

```bash
curl -X POST http://localhost:8123/webhook \
  -H "Content-Type: application/json" \
  -H "X-GitHub-Event: pull_request" \
  -d '{
    "action": "opened",
    "pull_request": {
      "number": 1195
    },
    "repository": {
      "owner": {
        "login": "niua-org"
      },
      "name": "UPYOG-NIUA"
    }
  }'
```

## Gemini Benefits

- ✅ Completely FREE
- ✅ 15 requests/minute (free tier)
- ✅ Fast responses
- ✅ No credit card required
- ✅ Good code review quality
