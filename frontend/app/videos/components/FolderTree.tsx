export default function FolderTree({ folders, tags, value, onChange }: {
  folders: any;
  tags: any;
  value: any;
  onChange: any;
}) {
  const handleFolderToggle = (folderId: number) => {
    const currentFolders = value.folders || [];
    const newFolders = currentFolders.includes(folderId)
      ? currentFolders.filter((id: number) => id !== folderId)
      : [...currentFolders, folderId];
    onChange({ ...value, folders: newFolders });
  };

  const handleTagToggle = (tagName: string) => {
    const currentTags = value.tags || [];
    const newTags = currentTags.includes(tagName)
      ? currentTags.filter((tag: string) => tag !== tagName)
      : [...currentTags, tagName];
    onChange({ ...value, tags: newTags });
  };

  return (
    <div className="space-y-4">
      <div>
        <h3 className="mb-2 text-xs font-semibold text-gray-600">폴더</h3>
        <div className="space-y-1">
          {Array.isArray(folders) && folders.map((folder: any) => (
            <label key={folder.id} className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={value.folders?.includes(folder.id) || false}
                onChange={() => handleFolderToggle(folder.id)}
                className="h-3 w-3"
              />
              <span>{folder.name}</span>
            </label>
          ))}
        </div>
      </div>
      
      <div>
        <h3 className="mb-2 text-xs font-semibold text-gray-600">태그</h3>
        <div className="space-y-1">
          {Array.isArray(tags) && tags.map((tag: any) => (
            <label key={tag.name} className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={value.tags?.includes(tag.name) || false}
                onChange={() => handleTagToggle(tag.name)}
                className="h-3 w-3"
              />
              <span>{tag.name} ({tag.count})</span>
            </label>
          ))}
        </div>
      </div>
    </div>
  );
}