# PR Review Application

An intelligent AI-powered Pull Request review system that automatically analyzes code changes and provides detailed feedback using OpenAI GPT-4 or Google Gemini.

## 🚀 Features

- **Automated PR Analysis**: Automatically reviews pull requests when opened/updated
- **AI-Powered Reviews**: Uses OpenAI GPT-4 or Google Gemini for intelligent code analysis
- **Line-by-Line Comments**: Provides specific feedback on individual code lines
- **GitHub Integration**: Seamlessly integrates with GitHub webhooks and API
- **Multiple AI Providers**: Support for both OpenAI and Google Gemini
- **Frontend Integration**: REST API for manual PR review requests
- **Smart Filtering**: Reviews only modified lines, ignores unchanged code
- **Rate Limiting**: Built-in rate limiting to respect API quotas

## 🏗️ Architecture

### Core Components

1. **WebhookController**: Handles GitHub webhook events and manual review requests
2. **ReviewService**: Orchestrates the entire review process
3. **GitHubService**: Manages GitHub API interactions
4. **OpenAIService**: Handles OpenAI GPT-4 integration
5. **GeminiService**: Handles Google Gemini integration (optional)

### Data Models

- **PullRequest**: Represents PR metadata
- **PRFile**: Represents changed files with patches
- **LineComment**: Represents individual review comments
- **AIResponse**: Handles AI service responses

## 🔄 How It Works

### Automatic Webhook Flow

1. **GitHub Event**: PR opened/updated/reopened triggers webhook
2. **Event Processing**: WebhookController validates event type and action
3. **File Analysis**: GitHubService fetches changed files and patches
4. **AI Review**: OpenAIService analyzes code changes line by line
5. **Comment Mapping**: Maps AI suggestions to specific file positions
6. **GitHub Posting**: Posts review comments back to GitHub PR

### Manual Review Flow

1. **Frontend Request**: POST to `/webhook/review` with PR URL
2. **URL Parsing**: Extracts owner/repo/PR number from GitHub URL
3. **Same Process**: Follows identical review flow as webhook

### AI Analysis Process

1. **Patch Processing**: Analyzes git diff patches
2. **Line Mapping**: Creates line-to-position mapping for GitHub API
3. **Prompt Generation**: Builds structured prompts for AI analysis
4. **AI Processing**: Sends code changes to AI service
5. **Response Parsing**: Extracts structured feedback from AI response
6. **Validation**: Validates comments before posting

## 📋 Setup

### 1. Get API Keys

**GitHub Token:**
- Go to https://github.com/settings/tokens
- Generate new token (classic)
- Select `repo` scope for private repos or `public_repo` for public repos
- Copy the token

**OpenAI API Key:**
- Go to https://platform.openai.com/api-keys
- Create new secret key
- Copy the key
- Note: Requires paid OpenAI account for GPT-4

**Google Gemini API Key (FREE Alternative):**
- Go to https://aistudio.google.com/app/apikey
- Click "Create API Key"
- Copy the key
- Completely free with 15 requests/minute

### 2. Configure Application

**Option 1: Using application-local.properties (Recommended)**

1. Create/edit `src/main/resources/application-local.properties`:
```properties
github.token=ghp_your_actual_token
openai.api.key=sk-your_actual_key
# OR for Gemini
gemini.api.key=your_gemini_key
```

2. Run with profile:
```bash
mvn spring-boot:run -Dspring.profiles.active=local
```

**Option 2: Using environment variables**

```bash
export GITHUB_TOKEN=your-github-token
export OPENAI_API_KEY=your-openai-api-key
# OR
export GEMINI_API_KEY=your-gemini-key
mvn spring-boot:run
```

### 3. Build and Run

```bash
# Build the application
mvn clean install

# Run the application
mvn spring-boot:run

# Application starts on http://localhost:8124
```

## 🔗 API Endpoints

### Webhook Endpoint
```
POST http://localhost:8124/webhook
Headers:
  X-GitHub-Event: pull_request
  Content-Type: application/json
```

### Manual Review Endpoint
```
POST http://localhost:8124/webhook/review
Content-Type: application/json

Body:
{
  "prUrl": "https://github.com/owner/repo/pull/123"
}
```

### Test Endpoint
```
GET http://localhost:8124/webhook
```

## 🔧 Configuration

### Application Properties

```properties
# Server Configuration
server.port=8124
spring.application.name=prReview

# GitHub Integration
github.token=your_github_token

# AI Service Configuration (choose one)
openai.api.key=your_openai_key
gemini.api.key=your_gemini_key
```

### Review Limits

- **Max Files**: 10 files per PR (configurable in ReviewService)
- **Rate Limiting**: 1 second delay between file reviews
- **Comment Validation**: Filters invalid/duplicate comments
- **Position Mapping**: Only comments on modified lines

## 🧪 Testing

### Test Webhook Locally

```bash
curl -X POST http://localhost:8124/webhook \
  -H "Content-Type: application/json" \
  -H "X-GitHub-Event: pull_request" \
  -d '{
    "action": "opened",
    "pull_request": {
      "number": 123
    },
    "repository": {
      "owner": {
        "login": "your-username"
      },
      "name": "your-repo"
    }
  }'
```

### Test Manual Review

```bash
curl -X POST http://localhost:8124/webhook/review \
  -H "Content-Type: application/json" \
  -d '{
    "prUrl": "https://github.com/owner/repo/pull/123"
  }'
```

## 🔍 Review Process Details

### What Gets Reviewed

- ✅ **New lines** (lines starting with `+` in diff)
- ✅ **Modified files** with valid patches
- ✅ **Code quality** issues
- ✅ **Security vulnerabilities**
- ✅ **Best practices** violations
- ✅ **Performance** concerns

### What Gets Ignored

- ❌ **Deleted lines** (lines starting with `-`)
- ❌ **Unchanged context** lines
- ❌ **Binary files**
- ❌ **Files without patches**
- ❌ **Large files** (handled gracefully)

### AI Prompt Structure

The system sends structured prompts to AI services:

```
You are a code reviewer. Review the following code changes and return ONLY a JSON array.

CRITICAL RULES:
1. Return ONLY valid JSON array: [{"line":15,"comment":"issue description"}]
2. Only comment on NEW lines (lines starting with +)
3. Use simple text in comments - NO special characters
4. Keep comments under 200 characters
5. If no issues found, return empty array: []

Code changes:
[Numbered diff with line numbers]
```

## 🚀 Deployment

### GitHub Webhook Setup

1. Go to your repository → Settings → Webhooks
2. Add webhook URL: `https://your-domain.com/webhook`
3. Content type: `application/json`
4. Events: Select "Pull requests"
5. Active: ✅

### Production Deployment

```bash
# Build JAR
mvn clean package

# Run with production profile
java -jar target/prReview-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=prod \
  --server.port=8080
```

### Docker Deployment

```dockerfile
FROM openjdk:17-jdk-slim
COPY target/prReview-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

## 🔒 Security Notes

- **Never commit API keys** to version control
- **Use environment variables** in production
- **Rotate keys regularly**
- **Monitor API usage** and costs
- **Validate webhook signatures** (recommended for production)
- **Use HTTPS** in production
- **Implement rate limiting** for public endpoints

## 🐛 Troubleshooting

### Common Issues

**1. "No position mapping found"**
- Check if the file has valid git diff patches
- Ensure the PR has actual code changes

**2. "GitHub API Error 422"**
- Verify commit SHA is valid and recent
- Check if the position mapping is correct

**3. "OpenAI API Error"**
- Verify API key is valid and has credits
- Check if the prompt is within token limits

**4. "Comments not appearing"**
- Check if review was submitted (not just created)
- Verify the PR is not from a fork (different permissions)

### Debug Logging

Enable debug logging in `application.properties`:

```properties
logging.level.upyog.prReview=DEBUG
logging.level.org.springframework.web.reactive.function.client=DEBUG
```

## 📊 Monitoring

### Key Metrics

- **Review Success Rate**: Percentage of successful reviews
- **API Response Times**: GitHub and AI service latencies
- **Comment Quality**: Manual validation of AI suggestions
- **Cost Tracking**: AI service usage and costs

### Logs to Monitor

- `Starting PR review for {owner}/{repo} #{number}`
- `Collected {count} total comments from {files} files`
- `Successfully posted review {id} - State: {state}`
- `Error processing PR review: {error}`

## 🔄 Future Enhancements

- [ ] **Multi-language Support**: Support for more programming languages
- [ ] **Custom Rules**: Configurable review rules per repository
- [ ] **Integration Tests**: Automated testing with mock GitHub API
- [ ] **Metrics Dashboard**: Web UI for monitoring review statistics
- [ ] **Webhook Signature Validation**: Enhanced security
- [ ] **Batch Processing**: Handle multiple PRs efficiently
- [ ] **Comment Threading**: Reply to existing review threads
- [ ] **Learning System**: Improve AI prompts based on feedback

## 📝 Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests if applicable
5. Submit a pull request

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.