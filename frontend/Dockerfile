# * DEVELOPMENT STAGE
FROM node:22-alpine AS development

WORKDIR /app
COPY package*.json ./

# Build
RUN npm install

COPY . .


EXPOSE 5173
CMD ["npm", "run", "dev", "--", "--host", "0.0.0.0", "--port", "5173"]



# * BUILD STAGE
FROM node:22-alpine AS build

WORKDIR /app
COPY package*.json ./

RUN npm ci --legacy-peer-deps

COPY . .

RUN npm run build



# * PRODUCTION STAGE
FROM nginx:stable-alpine AS production

COPY --from=build /app/dist /usr/share/nginx/html
COPY --from=build /app/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 3000