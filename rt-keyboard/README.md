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
