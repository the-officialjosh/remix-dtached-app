#!/bin/bash
set -e

# --- Colors ---
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

echo -e "${GREEN}🚀 Dtached — Production Deployment${NC}"
echo "======================================="

# --- Check .env.production ---
ENV_FILE=".env.production"
if [ ! -f "$ENV_FILE" ]; then
    echo -e "${RED}❌ $ENV_FILE not found!${NC}"
    echo "   Copy .env.example to .env.production and fill in real values."
    exit 1
fi

# Source the env file to check values
set -a
source "$ENV_FILE"
set +a

# --- Validate required vars ---
REQUIRED_VARS=("DB_PASSWORD" "JWT_SECRET")
MISSING=false
for var in "${REQUIRED_VARS[@]}"; do
    if [ -z "${!var}" ]; then
        echo -e "${RED}❌ Missing required variable: $var${NC}"
        MISSING=true
    fi
done

if [ "$MISSING" = true ]; then
    echo -e "${YELLOW}   Please fill in all required values in $ENV_FILE${NC}"
    exit 1
fi

# --- Warn about dev secrets ---
if [[ "$JWT_SECRET" == *"change-in-production"* ]]; then
    echo -e "${YELLOW}⚠️  JWT_SECRET looks like a dev placeholder. Generating a secure one...${NC}"
    NEW_SECRET=$(openssl rand -base64 64 | tr -d '\n')
    # macOS-compatible sed
    if [[ "$OSTYPE" == "darwin"* ]]; then
        sed -i '' "s|^JWT_SECRET=.*|JWT_SECRET=$NEW_SECRET|" "$ENV_FILE"
    else
        sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$NEW_SECRET|" "$ENV_FILE"
    fi
    echo -e "${GREEN}   ✅ Generated and saved new JWT_SECRET${NC}"
    export JWT_SECRET="$NEW_SECRET"
fi

if [[ "$DB_PASSWORD" == "dtached_dev_pass" ]]; then
    echo -e "${RED}❌ DB_PASSWORD is still the dev default! Change it in $ENV_FILE${NC}"
    exit 1
fi

echo -e "${GREEN}✅ Environment validated${NC}"

# --- Build and deploy ---
echo ""
echo -e "${YELLOW}🔨 Building images (this may take a few minutes)...${NC}"
docker compose --env-file "$ENV_FILE" -f docker-compose.prod.yml build

echo ""
echo -e "${YELLOW}🚀 Starting services...${NC}"
docker compose --env-file "$ENV_FILE" -f docker-compose.prod.yml up -d

# --- Wait for health ---
echo ""
echo -e "${YELLOW}⏳ Waiting for backend to be healthy...${NC}"
ATTEMPTS=0
MAX_ATTEMPTS=30
until docker compose -f docker-compose.prod.yml ps backend | grep -q "healthy"; do
    ATTEMPTS=$((ATTEMPTS + 1))
    if [ $ATTEMPTS -ge $MAX_ATTEMPTS ]; then
        echo -e "${RED}❌ Backend did not become healthy in time.${NC}"
        echo "   Check logs: docker compose -f docker-compose.prod.yml logs backend"
        exit 1
    fi
    sleep 2
done

echo -e "${GREEN}✅ Backend is healthy${NC}"

# --- Print status ---
echo ""
echo "======================================="
echo -e "${GREEN}✅ Deployment complete!${NC}"
echo "======================================="
docker compose -f docker-compose.prod.yml ps
echo ""
echo -e "${YELLOW}Next steps:${NC}"
echo "  1. Point your domain's DNS A record to this server's IP"
echo "  2. Update ssl_certificate paths in frontend/nginx.prod.conf with your domain"
echo "  3. Install Certbot and get SSL: certbot certonly --webroot -w ./certbot/www -d yourdomain.com"
echo "  4. Restart frontend: docker compose -f docker-compose.prod.yml restart frontend"
echo ""
