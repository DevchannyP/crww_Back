'use client';

import { useState } from 'react';

interface YamlEditorProps {
  initial: string;
  onChange: (value: string) => void;
}

export default function YamlEditor({ initial, onChange }: YamlEditorProps) {
  const [text, setText] = useState(initial);

  const handleChange = (value: string) => {
    setText(value);
    onChange(value);
  };

  return (
    <div className="space-y-2">
      <textarea
        className="w-full h-96 bg-gray-900 text-gray-100 p-3 font-mono text-sm rounded border"
        value={text}
        onChange={(e) => handleChange(e.target.value)}
        placeholder="Enter YAML configuration..."
      />
      <div className="text-xs text-gray-500">
        YAML format for TTS configuration
      </div>
    </div>
  );
}