# client

Client architecture split by feature:
- `lobby`: pre-game room flow
- `match`: in-game controller/model/adapters
- `handler`: network-facing interfaces/dispatch + client TCP/RMI handlers
- `view`: UI abstraction
- `bootstrap`: startup wiring
