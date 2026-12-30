FROM node:24-slim AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:stable
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
# 서버 컨테이너를 다시 만들어 주소가 바뀌어도 찾도록 Docker의 DNS로 확인한다.
RUN sed -i -e 's/cmdb\.example\.com/_/' \
    -e 's#proxy_pass http://127.0.0.1:8090;#resolver 127.0.0.11 valid=10s; set $cmdb http://cmdb-server:8090; proxy_pass $cmdb;#' \
    /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist /usr/share/nginx/html
