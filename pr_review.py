import os
import openai
import re
import math
from github import Github

# Initialize OpenAI API
client = openai.OpenAI(
    api_key=os.getenv('OPENAI_API_KEY')
)

# Initialize GitHub API
github_token = os.getenv('GITHUB_TOKEN')
g = Github(github_token)
try:
    repo = g.get_repo(os.getenv('GITHUB_REPOSITORY'))
except Exception as e:
    print(f"Failed to fetch repository: {str(e)}")
    exit(1)
pr_number = int(os.getenv('PR_NUMBER'))
pr = repo.get_pull(pr_number)

# Fetch PR files
files = pr.get_files()

# Dtached-specific review context
DTACHED_CONTEXT = """
You are reviewing code for Dtached, a sports tournament management platform.
Tech stack: React 19 + Vite 6 SPA (frontend), Spring Boot 4.0.3 / Java 25 (backend), PostgreSQL 16.

Key rules to enforce:
Frontend:
- No `any` types in TypeScript — define interfaces in types.ts
- No console.log — use structured error handling
- Use Tailwind design tokens (dark-first: bg-zinc-900, text-yellow-500)
- All user-facing strings via t() from LanguageContext
- Data fetched in App.tsx and passed as props (not in every component)
- Use Motion for animations (from 'motion/react')
- Use clsx + tailwind-merge for conditional classes
- Use lucide-react for icons (no other icon libraries)

Backend:
- No System.out.println — use SLF4J (@Slf4j)
- Controller → Service → Repository layering (no logic in controllers)
- Use MapStruct for entity ↔ DTO mapping
- Use Lombok (@Data, @Builder, @RequiredArgsConstructor)
- Never expose JPA entities in API responses
- No @Autowired field injection — use constructor injection
- Never modify existing Flyway migration files
"""

# Common secret patterns
common_patterns = [
    r'[a-zA-Z0-9]{32,}',
    r'[a-zA-Z0-9]{40}',
    r'[a-zA-Z0-9]{64}',
    r'-----BEGIN [A-Z ]+-----',
]

context_keywords = [
    'secret', 'token', 'password', 'passwd', 'apikey', 'api_key',
    'access_key', 'private_key', 'jwt_secret', 'stripe'
]


def calculate_entropy(data):
    if not data:
        return 0
    entropy = 0
    for x in set(data):
        p_x = data.count(x) / len(data)
        entropy -= p_x * math.log2(p_x)
    return entropy


def is_high_entropy_string(data, threshold=4.5):
    return calculate_entropy(data) > threshold


def check_context(content):
    for keyword in context_keywords:
        if keyword in content.lower():
            return True
    return False


def scan_secrets(content):
    secrets_found = []
    lines = content.split('\n')
    for i, line in enumerate(lines):
        for pattern in common_patterns:
            if re.search(pattern, line):
                secrets_found.append((i + 1, line))
                break
        if is_high_entropy_string(line):
            secrets_found.append((i + 1, line))
            break
        if check_context(line):
            secrets_found.append((i + 1, line))
            break
    return secrets_found


def review_code_with_openai(content, filename):
    # Determine file context
    is_frontend = filename.startswith('frontend/') or filename.endswith(('.tsx', '.ts'))
    is_backend = filename.startswith('backend/') or filename.endswith('.java')
    is_migration = 'migration' in filename.lower() or filename.endswith('.sql')

    layer_context = ""
    if is_frontend:
        layer_context = "This is frontend code (React SPA / TypeScript). Check for: any types, console.log, hardcoded colors, missing i18n t() calls, react-router imports (banned)."
    elif is_backend:
        layer_context = "This is backend code (Spring Boot / Java 25). Check for: System.out.println, logic in controllers, exposed entities, missing @Transactional, manual DTO mapping."
    elif is_migration:
        layer_context = "This is a Flyway migration. Check for: safe SQL, naming (V{n}__{desc}.sql), no destructive changes, PostgreSQL 16 syntax."

    response = client.chat.completions.create(
        model="gpt-4o-mini",
        messages=[
            {
                "role": "system",
                "content": f"""You are a code reviewer for Dtached.
{DTACHED_CONTEXT}
{layer_context}

Provide feedback for each line needing changes. Be concise. Go straight to the point."""
            },
            {
                "role": "user",
                "content": f"Review the following changes from {filename}:\n\n{content}"
            }
        ],
    )
    review_text = response.choices[0].message.content.strip()

    review_comments = []
    lines = review_text.split('\n')
    for line in lines:
        if line.startswith("Line "):
            try:
                line_num, comment = line.split(": ", 1)
                line_num = int(line_num.replace("Line ", ""))
                review_comments.append((line_num, comment))
            except (ValueError, IndexError):
                continue
    return review_comments


def create_inline_comment(pull_request, body, path, line):
    pull_request.create_review(
        body=body,
        event='COMMENT',
        comments=[{
            'path': path,
            'position': line,
            'body': body
        }]
    )


# Review changes in each file
for file in files:
    try:
        patch = file.patch
        if patch:
            additions_only = "\n".join(
                [line for line in patch.splitlines()
                 if line.startswith('+') and not line.startswith('+++')]
            )
            if additions_only:
                reviews = review_code_with_openai(additions_only, file.filename)
                for line_num, review in reviews:
                    create_inline_comment(pr, review, file.filename, line_num)
    except Exception as e:
        print(f"Failed to review file {file.filename}: {str(e)}")

# Output summary
review_comment = "Code review completed. See inline comments for details."
with open(os.getenv('GITHUB_ENV'), 'a') as env_file:
    print(f"COMMENT_OUTPUT={review_comment}", file=env_file)
