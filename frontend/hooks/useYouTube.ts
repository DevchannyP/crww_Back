"use client";
import { useQuery } from "@tanstack/react-query";
import { PublishAPI, YTTemplatesAPI } from "@/lib/yt.endpoints";

export function useAccounts(){ return useQuery({ queryKey:["yt","accounts"], queryFn: ()=> PublishAPI.accounts.list() }); }
export function useChannels(){ return useQuery({ queryKey:["yt","channels"], queryFn: ()=> PublishAPI.channels.list() }); }
export function useTemplates(){ return useQuery({ queryKey:["yt","templates"], queryFn: ()=> YTTemplatesAPI.list() }); }
export function useTasks(channelId?:number){ return useQuery({ queryKey:["yt","tasks",channelId], queryFn: ()=> PublishAPI.tasks.list({ channelId }), enabled: !!channelId }); }
export function useQuota(channelId?:number){ return useQuery({ queryKey:["yt","quota",channelId], queryFn: ()=> PublishAPI.quota.get({ channelId }), enabled: !!channelId }); }
export function useAudit(channelId?:number){ return useQuery({ queryKey:["yt","audit",channelId], queryFn: ()=> PublishAPI.audit.list({ channelId }), enabled: !!channelId }); }