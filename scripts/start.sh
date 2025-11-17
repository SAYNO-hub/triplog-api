echo "Copying .env"
cp /home/ubuntu/app/.env /home/ubuntu/triplog/.env
sudo chmod -R 777 /home/ubuntu/triplog
sudo chown -R ubuntu:ubuntu /home/ubuntu/triplog/.gradle
sudo chmod -R 775 /home/ubuntu/triplog/.gradle

cd /home/ubuntu/triplog

echo "Building project"
./gradlew clean build -x test

echo "Starting Spring Boot"
nohup java -jar build/libs/TripLog-0.0.1-SNAPSHOT.jar > app.log 2>&1 &