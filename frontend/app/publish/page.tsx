"use client";
import { useState } from "react";
import AccountManager from "./components/AccountManager";
import ChannelManager from "./components/ChannelManager";
import UploadQueue from "./components/UploadQueue";
import PresetEditor from "./components/PresetEditor";
import TemplateStudio from "./components/TemplateStudio";
import RuleGuardPanel from "./components/RuleGuardPanel";
import Scheduler from "./components/Scheduler";
import LocalizationEditor from "./components/LocalizationEditor";
import PlaylistPicker from "./components/PlaylistPicker";
import CaptionManager from "./components/CaptionManager";
import ThumbnailPicker from "./components/ThumbnailPicker";

export default function PublishPage(){
  const [channelId, setChannelId] = useState<number|undefined>(undefined);
  const [templateId, setTemplateId] = useState<string|undefined>(undefined);

  return (
    <main className="grid grid-cols-1 gap-4 2xl:grid-cols-[360px_1fr]">
      <aside className="rounded-2xl border p-3 space-y-3">
        <AccountManager />
        <ChannelManager value={channelId} onChange={setChannelId}/>
        <PresetEditor channelId={channelId}/>
      </aside>
      <section className="rounded-2xl border p-3 space-y-3">
        <TemplateStudio value={templateId} onChange={setTemplateId}/>
        <RuleGuardPanel templateId={templateId} channelId={channelId}/>
        <Scheduler channelId={channelId} templateId={templateId}/>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          <LocalizationEditor />
          <PlaylistPicker />
          <CaptionManager />
          <ThumbnailPicker />
        </div>
        <UploadQueue channelId={channelId}/>
      </section>
    </main>
  );
}