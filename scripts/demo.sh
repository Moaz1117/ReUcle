#!/bin/sh
# End-to-end demo walk-through against the running docker compose stack.
# Usage:  sh scripts/demo.sh   (optionally HOST=1.2.3.4 sh scripts/demo.sh)
H=${HOST:-localhost}
call() { printf '\n>> %s %s\n' "$1" "$2"; curl -s -X "$1" "http://$H:$2"; echo; }
val() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }

echo "== 1. User: register, verify, login"
UID_=$(curl -s -X POST "http://$H:3001/users/register?name=Sara&email=sara$$@mail.com&password=pass123&address=5+Nile+St" | val userId)
echo "registered $UID_"
call POST "3001/users/verify?userId=$UID_"
call POST "3001/users/login?email=sara$$@mail.com&password=pass123"

echo "== 2. Bin: register bin, sensor reading pushes it over threshold"
call POST "3002/bins?binId=BIN-$$&customerId=$UID_"
call POST "3002/readings?binId=BIN-$$&fill=92"
call GET  "3002/bins/needing-collection"

echo "== 3. Analytics: fill prediction"
call POST "3011/analytics/readings?binId=BIN-$$&fill=50&hoursAgo=6"
call POST "3011/analytics/readings?binId=BIN-$$&fill=92"
call GET  "3011/analytics/predict?binId=BIN-$$&hours=6"
call GET  "3011/analytics/urgent"

echo "== 4. Collection + Fleet: schedule, dispatch truck, complete pickup"
call GET  "3004/vehicles/available"
TASK=$(curl -s -X POST "http://$H:3003/pickups?binId=BIN-$$" | val taskId)
echo "task $TASK"
call POST "3004/vehicles/dispatch?vehicleId=V1&driverId=D-7"
call POST "3003/dispatch?taskId=$TASK&vehicleId=V1"
call POST "3004/vehicles/load?vehicleId=V1&weight=12"
call POST "3003/complete?taskId=$TASK&weight=12"
call POST "3004/vehicles/return?vehicleId=V1"

echo "== 5. Material + Inventory: value the waste, stock it"
call GET  "3005/materials"
call GET  "3005/materials/reward?materialId=PLASTIC&weight=12"
call POST "3006/inventory/deposit?binId=BIN-$$&materialId=PLASTIC&weight=12"
call GET  "3006/inventory"

echo "== 6. Reward: credit customer share, check wallet"
call POST "3007/rewards/credit?customerId=$UID_&weight=12&rate=5"
call GET  "3007/rewards/wallet?customerId=$UID_"

echo "== 7. Shop: spend points (shop -> reward-service)"
call GET  "3009/shop/items"
call POST "3009/shop/orders?userId=$UID_&itemId=TOTE&quantity=1"
call GET  "3007/rewards/wallet?customerId=$UID_"

echo "== 8. Marketplace + Payment: sell recovered material to a recycler"
LST=$(curl -s -X POST "http://$H:3010/listings/create?materialId=PLASTIC&quantity=12&price=0.9" | val listingId)
call GET  "3010/listings"
call POST "3010/listings/reserve?listingId=$LST&buyerId=RecycleCo"
call POST "3008/payments?userId=RecycleCo&amount=10.8"
call POST "3010/listings/purchase?listingId=$LST"

echo "== 9. Notification: tell the customer"
call POST "3012/notifications/send?recipientId=$UID_&channel=SMS&message=Your+bin+was+collected.+60+points+added"
call GET  "3012/notifications"
