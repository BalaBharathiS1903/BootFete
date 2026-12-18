interface Window {
  firebase: { initializeApp(options: Record<string,string>): unknown; messaging(): unknown };
  SwaggerUIBundle: (options: Record<string,unknown>) => unknown;
}
declare module "https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js" {
  export function initializeApp(config: Record<string,string>, name:string): unknown;
}
declare module "https://www.gstatic.com/firebasejs/11.10.0/firebase-messaging.js" {
  export function isSupported(): Promise<boolean>;
  export function getMessaging(app:unknown): unknown;
  export function onMessage(instance:unknown, callback:()=>void): void;
  export function getToken(instance:unknown, options:object): Promise<string>;
  export function deleteToken(instance:unknown): Promise<boolean>;
}
