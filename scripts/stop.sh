echo "Copying .env"
cp /home/ubuntu/app/.env /home/ubuntu/triplog/triplog-api/.env

cd /home/ubuntu/triplog/triplog-api

echo "Building project"
./gradlew clean build -x test

echo "Starting Spring Boot"
nohup java -jar build/libs/TripLog-0.0.1-SNAPSHOT.jar > app.log 2>&1 &