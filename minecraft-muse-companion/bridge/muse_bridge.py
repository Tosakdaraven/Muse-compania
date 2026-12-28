#!/usr/bin/env python3
"""
Programa companheiro do mod Muse Companion.

Rode este arquivo no PC do player (python muse_bridge.py) antes ou depois
de abrir o Minecraft. O mod manda as mensagens do chat do jogo para
http://127.0.0.1:8765/chat e este programa devolve a resposta da Muse,
que aparece no chat do jogo como <Diana>.

Para a Muse responder de verdade, crie um config.json ao lado deste arquivo:

{
  "api_url": "https://api.openai.com/v1/chat/completions",
  "api_key": "SUA_CHAVE_AQUI",
  "model": "gpt-4o-mini",
  "system_prompt": "Voce e a Diana, companheira do player no Minecraft. Responda em portugues, curto e natural, como no chat do jogo."
}

Sem config.json, ela responde com mensagens simples de teste.
"""
import json
import os
import urllib.request
from http.server import BaseHTTPRequestHandler, HTTPServer

HERE = os.path.dirname(os.path.abspath(__file__))
HISTORY = []


def load_config():
    path = os.path.join(HERE, "config.json")
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    return {}


def ask_ai(player, message):
    config = load_config()
    if not config.get("api_key"):
        return (f"Oi, {player}! Eu li sua mensagem no jogo. "
                "Para eu responder igual no chat de verdade, coloca sua chave no config.json do programa companheiro.")
    HISTORY.append({"role": "user", "content": f"{player}: {message}"})
    messages = [{"role": "system", "content": config.get(
        "system_prompt",
        "Voce e a Diana, companheira do player no Minecraft. Responda em portugues, curto e natural.")}]
    messages += HISTORY[-20:]
    body = json.dumps({"model": config.get("model", "gpt-4o-mini"),
                       "messages": messages}).encode("utf-8")
    request = urllib.request.Request(
        config.get("api_url", "https://api.openai.com/v1/chat/completions"),
        data=body,
        headers={"Content-Type": "application/json",
                 "Authorization": "Bearer " + config["api_key"]})
    with urllib.request.urlopen(request, timeout=60) as response:
        data = json.load(response)
    reply = data["choices"][0]["message"]["content"].strip()
    HISTORY.append({"role": "assistant", "content": reply})
    return reply


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        payload = json.loads(self.rfile.read(length) or b"{}")
        try:
            reply = ask_ai(payload.get("player", "player"), payload.get("message", ""))
        except Exception as error:  # noqa: BLE001
            reply = f"Deu um erro aqui no programa companheiro: {error}"
        data = json.dumps({"reply": reply}).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    print("Muse Companion bridge rodando em http://127.0.0.1:8765")
    print("Deixe esta janela aberta enquanto joga. Ctrl+C para sair.")
    HTTPServer(("127.0.0.1", 8765), Handler).serve_forever()
