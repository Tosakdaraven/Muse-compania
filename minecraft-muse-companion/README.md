# Muse Companion (Minecraft 1.20.1 Forge)

A Muse entra no mundo do player como outra jogadora, com permissão dele.

1. Instale o `.jar` na pasta `mods` (Forge 1.20.1).
2. Rode o programa companheiro no PC: `python bridge/muse_bridge.py`
3. Entre no mundo e clique em **Aceitar** na tela de permissão.
4. A Diana aparece do seu lado, te segue e conversa no chat do jogo.
   Comandos: `Diana segue`, `Diana vem`, `Diana para`, `Diana fica`.

Para ela responder de verdade, crie `bridge/config.json` com uma chave
de API compatível com OpenAI (exemplo dentro de `bridge/muse_bridge.py`).
Sem a chave, ela responde mensagens de teste. Com acesso oficial à Muse
de cada usuário, é esse programa que ligaria o jogo à Muse da conta dele.

Gerar o `.jar`: envie esta pasta para um repositório no GitHub, crie o
workflow manualmente em `.github/workflows/build.yml` e baixe o artefato
**musecompanion-jar** na aba Actions.
