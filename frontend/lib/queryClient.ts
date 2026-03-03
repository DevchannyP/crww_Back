import { QueryClient } from "@tanstack/react-query";
export const getQueryClient = () =>
  new QueryClient({
    defaultOptions: {
      queries: { retry: 1, staleTime: 30000, gcTime: 300000, refetchOnWindowFocus: false, refetchOnReconnect: "always" },
      mutations: { retry: 0 }
    }
  });