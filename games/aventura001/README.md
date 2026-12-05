# Aventura 001 — Ecos do Horizonte

Primeiro protótipo Android da divisão RT Games, desenvolvido como projeto independente dentro do repositório Android Space.

## Identidade da primeira versão
- Orientação vertical (portrait).
- Aventura 3D em primeira pessoa.
- Cinco níveis iniciais com ambientes, objetivos e paletas sonoras diferentes.
- Controles táteis grandes, com nomes e descrições acessíveis.
- Orientação por voz do próprio jogo usando TTS do dispositivo quando disponível.
- Objetivos com áudio posicional 3D.
- Efeitos gerados por código em WAV PCM signed 24-bit / 48 kHz.
- Música ambiente procedural moderna, com drones e texturas, sem estética 8-bit.

## Níveis
1. Vale dos Sussurros — floresta antiga.
2. Ponte das Correntes — desfiladeiro.
3. Ruínas do Eco — templo esquecido.
4. Gruta das Águas — caverna subterrânea.
5. Farol do Horizonte — costa e falésias.

## Gerar os sons
`python3 tools/generate_audio.py`

Os arquivos são mono WAV, PCM signed integer 24-bit, 48.000 Hz. O jogo posiciona os sinais de objetivo no espaço 3D; o motor de áudio faz a espacialização durante a execução.

## Compilar
O workflow independente `.github/workflows/game-adventure.yml` instala Godot 4.4.1 e exporta um APK Android de depuração. Ele só é acionado por alterações em `games/aventura001/**` ou manualmente. Não altera nem substitui o workflow do Android Space.

## Limitações desta primeira versão
Esta é uma primeira versão técnica jogável, não um lançamento comercial final. A narração usa o TTS do sistema quando disponível; a integração profunda com TalkBack e a camada HRTF dedicada serão aprofundadas nas próximas versões. O ambiente e os objetivos são protótipos 3D e serão expandidos com arte, animações, personagens e missões.
