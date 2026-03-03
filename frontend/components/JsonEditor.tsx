'use client';

import { useState } from 'react';

interface JsonEditorProps {
  initial: any;
  onChange: (value: any) => void;
}

export default function JsonEditor({ initial, onChange }: JsonEditorProps) {
  const [text, setText] = useState(JSON.stringify(initial, null, 2));
  const [error, setError] = useState<string>('');

  const handleChange = (value: string) => {
    setText(value);
    setError('');
    
    try {
      const parsed = JSON.parse(value);
      onChange(parsed);
    } catch (e) {
      setError('Invalid JSON format');
    }
  };

  return (
    <div className="space-y-2">
      <textarea
        className="w-full h-96 bg-gray-900 text-gray-100 p-3 font-mono text-sm rounded border"
        value={text}
        onChange={(e) => handleChange(e.target.value)}
        placeholder="Enter JSON..."
      />
      {error && (
        <p className="text-red-500 text-sm">{error}</p>
      )}
    </div>
  );
}