# Frontend — визуализация генплана РЦ

> **frontend опционален.** Основной продукт — бэкенд `backend/`. Этот фронт —
> одна страница визуализации транспортных визитов на генплане РЦ. Если он не
> нужен, папку `frontend/` можно удалить — бэкенд от этого не зависит.

## Что это

Next.js 15 (App Router) + React 19 + TypeScript + Tailwind CSS. Страница `/`
показывает живой генплан распределительного центра:

- **SVG-схема** (`YardMap`): рисуется по конфигурации с бэкенда (`GET /api/yard`):
  шлагбаумы, двор и доки берут координаты из ответа, а не из хардкода.
- **Иконка ТС** (`VehicleMarker`): позиция по статусу визита, подпись `vehicle_id`,
  `status`, `dock_id`.
- **Список визитов** (`VisitList`) с фильтром по статусу (`StatusBadge`).
- **Real-time**: `useVisits` подписывается на `GET /api/visits/stream` (SSE) и
  обновляет список при каждом изменении статуса; fallback — polling каждые 3 с,
  если `EventSource` недоступен.

Маппинг «статус → позиция» — `positionForVisit` в `src/lib/yard.ts` (по данным `/api/yard`).

## Аутентификация

Бэкенд защищён JWT. Фронт автоматически логинится как демо-пользователь `viewer`
(`src/lib/auth.ts`) и подставляет `Authorization: Bearer` к `GET /api/visits`.
Переопределить — через `NEXT_PUBLIC_USERNAME` / `NEXT_PUBLIC_PASSWORD`.

SSE-стрим (`/api/visits/stream`) публичный: нативный `EventSource` не умеет слать
заголовки (см. trade-off в `README.md`).

## Запуск

```bash
cd frontend
npm install
npm run dev          # http://localhost:3000
```

Запросы `/api/*` проксируются на бэкенд через `next.config.js`
(`BACKEND_URL`, по умолчанию `http://localhost:8080`). Перед запуском поднимите
бэкенд (`docker compose up` или `cd backend && ./mvnw spring-boot:run`).

## Тесты

```bash
npm test             # vitest run
```

- `src/lib/yard.test.ts` — маппинг «статус → позиция» (все статусы + доки + fallback).
- `src/components/VehicleMarker.test.tsx` — рендер иконки ТС (React Testing Library).
