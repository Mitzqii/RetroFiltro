# 📼 RetroFiltro

Filtro CRT / VHS / fósforo verde / Game Boy / filme antigo por cima da tela do Android,
com notificação fixa: **Desligar/Ligar**, **Próximo filtro** e **Sair**.

## Como gerar o APK

### Opção A: Android Studio (PC)
1. Instale o Android Studio (grátis).
2. `File > Open` e escolha a pasta `RetroFiltro`.
3. Espere o Gradle sincronizar (na primeira vez ele baixa um monte de coisa).
4. `Build > Build App Bundle(s) / APK(s) > Build APK(s)`.
5. O APK sai em `app/build/outputs/apk/debug/app-debug.apk`. Mande pro celular e instale
   (o Android vai pedir pra liberar "instalar apps de fontes desconhecidas").

### Opção B: GitHub (sem instalar nada no PC)
1. Crie um repositório no GitHub e suba esta pasta inteira.
2. Aba **Actions** → workflow **Gerar APK** roda sozinho.
3. Quando terminar, baixe o artefato **RetroFiltro-apk** (é um .zip com o APK dentro).

## Primeiro uso no celular
1. Abra o app e toque em **Dar permissão de sobreposição** → ative "Aparecer sobre outros apps".
2. Aceite a permissão de notificações.
3. Escolha o filtro, ajuste a intensidade e toque **Ligar filtro**.
4. Dica: em Configurações > Apps > RetroFiltro > Bateria, deixe **Sem restrições**,
   senão alguns celulares (Xiaomi, Samsung, Motorola…) matam o serviço.

## Limitações (culpa do Android, não minha)
- O filtro **não distorce** a imagem dos outros apps (sem curvatura de tubo, sem separar RGB de verdade).
  Ele só desenha camadas semi-transparentes por cima. Pra distorcer de verdade teria que gravar a tela
  e redesenhar, o que dá atraso e come bateria.
- A partir do Android 12, a película tem opacidade máxima de 80% — senão o sistema bloqueia os toques.
- Some em algumas telas protegidas: tela de bloqueio, painel de notificações, telas de permissão,
  alguns apps de banco.
- Aparece nos prints de tela. (Isso é feature.)
- Animação a 30 fps o tempo todo gasta um pouco de bateria. Os filtros Game Boy e fósforo verde são os mais leves.
