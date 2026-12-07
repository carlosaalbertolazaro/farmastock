FROM node:22-alpine

WORKDIR /app

COPY package.json ./
RUN npm install --omit=dev

COPY . .

ENV NODE_ENV=production
ENV PORT=3000
ENV DATA_FILE=/data/db.json

VOLUME ["/data"]
EXPOSE 3000

CMD ["npm", "start"]
