# Крепость


[![Node](https://img.shields.io/badge/Node-22.21-1)](https://nodejs.org/en)
![Vite React.ts](https://img.shields.io/badge/Vite-React.ts-646CFF)
![Docker](https://img.shields.io/badge/Docker-ffffff?logo=docker)


## Запуск


### Клонирование проекта
```bash
git clone https://github.com/black-evil-dragon/request2W1n-2026.git
cd case_lab
```

### Настройка `.env`

В проекте лежит файл `template.env`, который нужно скопировать и создать `.env` на его основе и заполнить необходимыми данными.

Важно заполнить все переменные из `REQUIRED` секции. Остальные конфигурируются для локальной разработки или затираются при поднятии docker-контейнера (в зависимости от конфга).

Чтобы узнать, какие переменные затираются, можно посмотреть в  `docker-compose.*.yml` группу `environment`. Если переменные совпадают, в работу попадут переменные указанные в docker-конфиге.

Редактировать их не рекомендуется и править их без надобности!


### Локальный запуск (Dev-режим)

Запустите docker-compose для разработки с помощью команды
```bash
docker compose up -d
```

### Запуск с build-стенда
```bash
docker compose -f docker-compose.prod.yml up -d
```
