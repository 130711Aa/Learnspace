#!/usr/bin/env bash
set -euo pipefail

DOMAIN="${1:-34-168-192-235.sslip.io}"
INSTALL_DIR="/opt/learnspace-proxy"

echo "==> Installing Node.js 22 LTS & Caddy..."
sudo apt-get update -y
sudo apt-get install -y curl gnupg debian-keyring debian-archive-keyring apt-transport-https

if ! command -v node >/dev/null 2>&1; then
  curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
  sudo apt-get install -y nodejs
fi

if ! command -v caddy >/dev/null 2>&1; then
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list >/dev/null
  sudo apt-get update -y
  sudo apt-get install -y caddy
fi

echo "==> Setting up ${INSTALL_DIR}..."
sudo mkdir -p "${INSTALL_DIR}"
if [ -f "./server.mjs" ]; then
  sudo cp ./server.mjs "${INSTALL_DIR}/server.mjs"
fi

if [ ! -f "${INSTALL_DIR}/.env" ]; then
  sudo tee "${INSTALL_DIR}/.env" >/dev/null <<'EOF'
PORT=8080
HOST=127.0.0.1
GROQ_BASE_URL=https://api.groq.com/openai/v1
GROQ_API_KEY=PASTE_YOUR_GROQ_KEY_HERE
GROQ_VISION_MODEL=meta-llama/llama-4-scout-17b-16e-instruct
GROQ_TEXT_MODEL=llama-3.3-70b-versatile
PREFER_GROQ_TEXT=true
TOKENROUTER_BASE_URL=https://api.tokenrouter.com/v1
TOKENROUTER_API_KEY=PASTE_YOUR_TOKENROUTER_KEY_HERE
TOKENROUTER_TEXT_MODEL=deepseek/deepseek-v4.1-flash-1017-free
TOKENROUTER_VISION_MODEL=
GEMINI_API_KEY=

# Supabase Auth + wallet (AI calls now require a logged-in Supabase user)
AI_REQUIRE_AUTH=1
AI_TEXT_CREDIT_COST=1
AI_AUDIO_CREDIT_COST=1
# Defaults already point to the Learnspace Supabase project. Override if needed.
SUPABASE_URL=https://bcmpfokmuegoomcnpxis.supabase.co
# SUPABASE_ANON_KEY=<isi kalau memakai project Supabase lain>
EOF
  sudo chmod 600 "${INSTALL_DIR}/.env"
fi

echo "==> Configuring systemd service..."
sudo tee /etc/systemd/system/learnspace-proxy.service >/dev/null <<EOF
[Unit]
Description=Learnspace AI Proxy Server
After=network.target

[Service]
Type=simple
WorkingDirectory=${INSTALL_DIR}
EnvironmentFile=${INSTALL_DIR}/.env
ExecStart=/usr/bin/node ${INSTALL_DIR}/server.mjs
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF

sudo systemctl daemon-reload
sudo systemctl enable learnspace-proxy
sudo systemctl restart learnspace-proxy

echo "==> Configuring Caddy HTTPS reverse proxy for ${DOMAIN}..."
sudo tee /etc/caddy/Caddyfile >/dev/null <<EOF
${DOMAIN} {
    reverse_proxy 127.0.0.1:8080 {
        flush_interval -1
    }
}
EOF

sudo systemctl enable caddy
sudo systemctl restart caddy

echo ""
echo "==> Done! Now edit ${INSTALL_DIR}/.env with your API key(s):"
echo "    sudo nano ${INSTALL_DIR}/.env"
echo "    sudo systemctl restart learnspace-proxy"
echo "    curl -s https://${DOMAIN}/health"
