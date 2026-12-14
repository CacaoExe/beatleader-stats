# Как мы работаем

## Ветки
- В `main` не пушим, только через PR.
- Ветка на задачу: `feat/<issue>-<кратко>`, `fix/<issue>-<кратко>`, `chore/...`, `docs/...`
  Пример: `feat/12-scores-paging`
- Одна задача = одна ветка.

## Коммиты
[Conventional Commits](https://www.conventionalcommits.org/ru/): `feat(scores): add paging`, `fix(highlights): parse v4 Info.dat`, `test(...)`, `chore(...)`, `docs(...)`.

## Pull Request
1. Перед PR: `./gradlew lint detekt test` зелёный поверх свежего `main`. GitHub Actions повторяет проверку.
2. Заполни шаблон PR, укажи `Closes #<номер>`, если есть issue.
3. Ревью делает второй разработчик. Сливаем merge-коммитом.

## Задачи
- Все задачи в Issues с метками `bug`, `enhancement` и другими; кто взял задачу, назначает её на себя.

## Общие модули
`:core:model` и интерфейсы репозиториев меняются только отдельным PR, который смотрят оба.
