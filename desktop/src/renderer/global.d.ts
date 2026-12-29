import type { WorkHubApi } from '../preload/preload';

declare global {
  interface Window {
    workhub: WorkHubApi;
  }
}

export {};
