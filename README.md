# Trilha

Áudios em `.zip` viram uma trilha: cada ilha toca 3 vezes, espera o bloquinho e toca mais 2.

    ./gradlew --offline :app:testReleaseUnitTest :app:assembleRelease
    adb install -r app/build/outputs/apk/release/app-release.apk

- Adicione o zip pelo botão, por "Abrir com" ou por "Compartilhar". Arquivos `NIVEL_001-005.mp3` viram unidades e ilhas em ordem.
- Os áudios ficam só no armazenamento privado do app. Nenhum áudio vai para o repositório.
- Segue o idioma do celular: inglês por padrão, português em celulares em português.
