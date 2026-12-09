# RT Keyboard

Teclado Android independente da RT Technology Group, mantido neste repositório em módulo próprio.

## Primeira etapa

- Método de entrada Android próprio, selecionável nas configurações do sistema.
- Layout inicial QWERTY, números/símbolos, Shift, apagar, espaço e Enter.
- Rótulos acessíveis nos controles.
- Permissão de microfone e botão de ditado em português do Brasil.

## Inteligência artificial — arquitetura

O ditado inicial usa o reconhecedor de fala disponível no Android como base funcional. A etapa RT AI Engine adicionará transcrição OpenAI e pós-processamento para pontuação, capitalização e correção conservadora.

O modelo recomendado atualmente para transcrição de áudio gravado é `gpt-transcribe`; para áudio contínuo em tempo real, a documentação indica `gpt-live-transcribe`. O fluxo de pós-processamento deve apenas organizar pontuação e capitalização sem inventar palavras ou alterar a intenção.

**Segurança:** não colocar uma chave OpenAI diretamente no APK nem no repositório. A integração de produção deve passar por um backend seguro que guarda a chave e aplica limites de uso. A autenticação ChatGPT/Codex não é uma chave de API.

## Áudio

Os sons próprios do teclado serão adicionados como arquivos PCM de alta qualidade, com geração/processamento por ferramentas Python. A indicação “24 bits” descreve a profundidade dos arquivos de áudio; o Android poderá reproduzi-los por seu caminho de áudio com a conversão suportada pelo dispositivo.

## 0.4.0 — versão de testes

- Consulta do manifesto remoto de avisos em `updates/rt-keyboard-notices.json`.
- Verificação do manifesto de atualização e exibição de avisos remotos nas configurações.
- O aviso remoto de teste está ativo para validar a comunicação com o GitHub.
- O RT Connect implementa a autorização open-source da OpenAI por navegador e callback local 127.0.0.1, sem domínio próprio, client secret ou chave de API. A execução do Codex app-server ainda depende de um runtime compilado e validado para Android.

Esta versão é publicada como pré-lançamento para testes. A autenticação Codex não deve ser considerada funcional até a conclusão das etapas descritas em `docs/CHATGPT_CONNECT.md`.
